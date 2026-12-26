package dev.roll67;

import java.io.File;
import java.io.IOException;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.Locale;
import java.util.regex.Pattern;

/** Read only a Roll67 tree or one deliberately selected original. Never write inside the card. */
public final class Import {
    private static final Pattern FRAME = Pattern.compile("F(0[1-9]|10)[.](R67|JPG|ARW|SRC)");
    private final Path output;
    private final boolean archive = "1".equals(System.getenv("ROLL67_ARCHIVE"));
    private int added, identical, failed;

    private Import(Path destination) {
        output = destination;
    }

    private void export(Path source, Path name, Roll.Format format) throws IOException {
        Path out = output.resolve(name);
        Files.createDirectories(out.getParent());
        if (!out.getParent().toRealPath().startsWith(output) || Files.isSymbolicLink(out))
            throw new IOException("Unsafe destination " + out);
        if (format == null && Files.exists(out)) {
            if (Files.mismatch(source, out) != -1) throw new IOException("Different file already exists " + out);
            identical++;
            return;
        }
        Path tmp = Files.createTempFile(out.getParent(), ".roll67-", ".tmp");
        try {
            long crc;
            File original = source.toFile(), result = tmp.toFile();
            if (format == null) {
                Files.copy(source, tmp, StandardCopyOption.REPLACE_EXISTING);
                Crop.flush(result);
                if (Files.mismatch(source, tmp) != -1) throw new IOException("Copy verification failed");
                crc = -1;
            } else if (name.toString().endsWith(".ARW")) {
                crc = ArwCrop.write(original, result, format);
            } else {
                if (!Receipt.completeJpeg(original)) throw new IOException("Expected 6000×4000 Sony JPEG");
                crc = Crop.write(original, result, format);
            }
            if (Files.size(tmp) == 0 || (crc >= 0 && Crop.checksum(result) != crc))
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

    private void linked(Path root, Path frame, Path roll, String file) throws IOException {
        Receipt shot = Receipt.read(frame.toFile(), root.toFile());
        Path backup = Path.of("Originals").resolve(roll);
        String stem = file.substring(0, 3);
        // A previous verified import can be checked against the tiny receipt and the local
        // files alone. Avoid pulling every prior original over USB on each walk.
        Path link = output.resolve(backup.resolve(file));
        Path index = link.resolveSibling("." + file + ".verified");
        ArrayList<Path> files = new ArrayList<>();
        if (archive) {
            for (File original : shot.sources) {
                files.add(output.resolve(backup.resolve(stem + "-" + original.getName())));
                if (file.endsWith(".R67"))
                    files.add(output.resolve(roll.resolve(stem + original.getName().substring(8).toUpperCase(Locale.US))));
            }
            if (Files.isRegularFile(link, LinkOption.NOFOLLOW_LINKS) && Files.mismatch(frame, link) == -1
                    && Files.isRegularFile(index, LinkOption.NOFOLLOW_LINKS) && Files.size(index) < 1024
                    && Files.readString(index).equals(verified(files))) {
                identical += files.size() + 1;
                return;
            }
        }
        for (File original : shot.sources) {
            String ext = original.getName().toUpperCase(Locale.US).substring(8);
            Path source = original.toPath();
            if (archive) {
                Path copy = backup.resolve(stem + "-" + original.getName());
                export(source, copy, null);
                source = output.resolve(copy);
            }
            if (file.endsWith(".R67")) export(source, roll.resolve(stem + ext), shot.format);
        }
        if (archive) {
            export(frame, backup.resolve(file), null);
            String record = verified(files);
            if (record == null) throw new IOException("Incomplete archive");
            if (!Files.exists(index, LinkOption.NOFOLLOW_LINKS))
                Files.writeString(index, record, StandardOpenOption.CREATE_NEW);
        }
    }

    private static String verified(ArrayList<Path> files) throws IOException {
        StringBuilder record = new StringBuilder();
        for (Path path : files) {
            if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) return null;
            record.append(path.getFileName()).append(' ').append(Files.size(path))
                  .append(' ').append(Crop.checksum(path.toFile())).append('\n');
        }
        return record.toString();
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
                            if (file.endsWith(".R67") || file.endsWith(".SRC")) {
                                if (archive || file.endsWith(".R67")) linked(root, frame, roll, file);
                            } else export(frame, roll.resolve(file), null);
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
        if (card && (Files.isDirectory(out.resolve("DCIM")) || Files.isDirectory(out.resolve("ROLL67"))))
            throw new IOException("Choose a photo library, outside any camera card");
        if (out.startsWith(root)) throw new IOException("Choose a destination outside the source");
        Import importer = new Import(out);
        if (card) importer.card(source);
        else {
            String file = source.getFileName().toString().toUpperCase(Locale.US);
            if (!file.endsWith(".ARW") && !file.endsWith(".JPG")) throw new IOException("Choose an original ARW or JPG");
            importer.export(source, Path.of(file), Roll.Format.SENSOR);
        }
        System.out.printf("%d saved, %d identical, %d failed%n", importer.added, importer.identical, importer.failed);
        if (importer.failed != 0) System.exit(1);
        if (importer.added + importer.identical == 0) throw new IOException("No Roll67 frames found");
    }
}
