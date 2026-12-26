package dev.roll67;

import java.io.File;
import java.io.IOException;
import java.nio.file.*;
import java.util.Locale;
import java.util.regex.Pattern;

/** Read only a Roll67 tree or one deliberately selected original. Never write inside the card. */
public final class Import {
    private static final Pattern FRAME = Pattern.compile("F(0[1-9]|10)[.](R67|JPG|ARW)");
    private final Path output;
    private int added, identical, failed;

    private Import(Path destination) {
        output = destination;
    }

    private void export(Path source, Path name, boolean crop) throws IOException {
        Path out = output.resolve(name);
        Files.createDirectories(out.getParent());
        if (!out.getParent().toRealPath().startsWith(output) || Files.isSymbolicLink(out))
            throw new IOException("Unsafe destination " + out);
        Path tmp = Files.createTempFile(out.getParent(), ".roll67-", ".tmp");
        try {
            long crc;
            File original = source.toFile(), result = tmp.toFile();
            if (!crop) {
                crc = Crop.checksum(original);
                Files.copy(source, tmp, StandardCopyOption.REPLACE_EXISTING);
                Crop.flush(result);
            } else if (name.toString().endsWith(".ARW")) {
                crc = ArwCrop.write(original, result);
            } else {
                if (!Receipt.completeJpeg(original)) throw new IOException("Expected 6000×4000 Sony JPEG");
                crc = Crop.write(original, result, Roll.Format.FILM);
            }
            if (Files.size(tmp) == 0 || Crop.checksum(result) != crc)
                throw new IOException("Output verification failed");
            if (Files.exists(out)) {
                if (Files.mismatch(tmp, out) != -1) throw new IOException("Different file already exists " + out);
                identical++;
                return;
            }
            // An atomic, no-replace publish on a local Mac or Linux filesystem.
            Files.createLink(out, tmp);
            added++;
            System.out.println("Saved " + out);
        } finally { Files.deleteIfExists(tmp); }
    }

    private void card(Path root) throws IOException {
        Path rolls = root.resolve("ROLL67");
        if (Files.isSymbolicLink(rolls)) throw new IOException("Expected a Roll67 folder");
        try (DirectoryStream<Path> folders = Files.newDirectoryStream(rolls)) {
            for (Path dir : folders) {
                if (!dir.getFileName().toString().matches("R[0-9]{7}") || !Files.isDirectory(dir, LinkOption.NOFOLLOW_LINKS))
                    continue;
                try (DirectoryStream<Path> frames = Files.newDirectoryStream(dir)) {
                    for (Path frame : frames) {
                        String file = frame.getFileName().toString();
                        if (!FRAME.matcher(file).matches() || !Files.isRegularFile(frame, LinkOption.NOFOLLOW_LINKS)) continue;
                        Path roll = dir.getFileName();
                        try {
                            if (file.endsWith(".R67")) {
                                for (File original : Receipt.read(frame.toFile(), root.toFile())) {
                                    String ext = original.getName().toUpperCase(Locale.US).substring(8);
                                    export(original.toPath(), roll.resolve(file.substring(0, 3) + ext), true);
                                }
                            } else export(frame, roll.resolve(file), false);
                        } catch (IOException e) {
                            failed++;
                            System.err.println("Check " + frame + " — " + e.getMessage());
                        }
                    }
                }
            }
        }
    }

    public static void main(String[] args) throws IOException {
        if (args.length != 2) throw new IOException("Usage: import.sh CARD_OR_ORIGINAL DESTINATION");
        Path source = Path.of(args[0]).toRealPath();
        Path out = new File(args[1]).getCanonicalFile().toPath();
        boolean card = Files.isDirectory(source);
        Path root = card ? source : source.getParent();
        if (!card && root.getParent() != null && root.getParent().getFileName() != null
                && root.getParent().getFileName().toString().equalsIgnoreCase("DCIM"))
            root = root.getParent().getParent();
        if (out.startsWith(root)) throw new IOException("Choose a destination outside the source");
        Import importer = new Import(out);
        if (card) importer.card(source);
        else {
            String file = source.getFileName().toString().toUpperCase(Locale.US);
            if (!file.endsWith(".ARW") && !file.endsWith(".JPG")) throw new IOException("Choose an original ARW or JPG");
            importer.export(source, Path.of(file), true);
        }
        System.out.printf("%d saved, %d identical, %d failed%n", importer.added, importer.identical, importer.failed);
        if (importer.failed != 0) System.exit(1);
        if (importer.added + importer.identical == 0) throw new IOException("No Roll67 frames found");
    }
}
