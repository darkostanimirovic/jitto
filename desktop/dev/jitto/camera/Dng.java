package dev.jitto.camera;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Base64;

import static java.nio.charset.StandardCharsets.UTF_8;

/** Start LibRaw once per import and only if an actual conversion is needed. */
final class Dng implements AutoCloseable {
    private Process worker;
    private BufferedWriter requests;
    private BufferedReader replies;

    void write(Path source, Path temporary) throws IOException {
        if (worker == null) {
            String python = System.getenv("JITTO_PYTHON");
            String converter = System.getenv("JITTO_CONVERTER");
            if (python == null || converter == null) throw new IOException("Missing DNG converter");
            worker = new ProcessBuilder(python, "-u", converter, "--pipe")
                    .redirectError(ProcessBuilder.Redirect.INHERIT).start();
            requests = worker.outputWriter(UTF_8);
            replies = worker.inputReader(UTF_8);
        }
        // An arbitrary local directory name can contain whitespace or line breaks.
        requests.write(encoded(source) + " " + encoded(temporary) + "\n");
        requests.flush();
        String response = replies.readLine();
        if (!"OK".equals(response))
            throw new IOException(response == null ? "DNG converter stopped" : response);
    }

    private static String encoded(Path path) {
        return Base64.getEncoder().encodeToString(path.toString().getBytes(UTF_8));
    }

    public void close() throws IOException {
        if (worker == null) return;
        try {
            requests.close();
            replies.close();
            if (worker.waitFor() != 0) throw new IOException("DNG converter failed");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("DNG conversion interrupted", e);
        } finally {
            worker.destroy();
        }
    }
}
