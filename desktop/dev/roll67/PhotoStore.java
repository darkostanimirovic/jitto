package dev.roll67;

import java.io.IOException;
import java.nio.file.*;
import java.util.zip.CRC32;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

/** Writes go through one local staging file. The card and existing photos are read-only. */
final class PhotoStore implements AutoCloseable {
    private final Path root;
    private final Dng converter = new Dng();
    private final byte[] buffer = new byte[128 * 1024];
    final boolean archive = setting("ROLL67_ARCHIVE", false);
    final boolean dng = setting("ROLL67_DNG", false);
    final boolean arw = setting("ROLL67_KEEP_ARW", true) || !dng;
    int added, identical;

    private static boolean setting(String name, boolean defaultValue) {
        return switch (System.getenv().getOrDefault(name, defaultValue ? "1" : "0")) {
            case "1" -> true;
            case "0" -> false;
            default -> throw new IllegalArgumentException(name + " must be 0 or 1");
        };
    }

    PhotoStore(Path destination) {
        root = destination;
    }

    Path directory(Path relative) throws IOException {
        Path path = root;
        Files.createDirectories(path);
        for (Path component : relative) {
            path = path.resolve(component);
            if (!Files.exists(path, NOFOLLOW_LINKS)) Files.createDirectory(path);
            if (!Files.isDirectory(path, NOFOLLOW_LINKS)) throw new IOException("Unsafe destination " + path);
        }
        return path;
    }

    // CRC the incoming stream to avoid a second full read over USB.
    private void copy(Path source, Path temp) throws IOException {
        long length = Files.size(source);
        CRC32 crc = new CRC32();
        try (var in = Files.newInputStream(source); var out = Files.newOutputStream(temp)) {
            int count;
            while ((count = in.read(buffer)) != -1) {
                out.write(buffer, 0, count);
                crc.update(buffer, 0, count);
            }
        }
        Crop.flush(temp.toFile());
        if (Files.size(temp) != length || Files.size(source) != length || Crop.checksum(temp.toFile()) != crc.getValue())
            throw new IOException("Copy verification failed for " + source);
    }

    private static void crop(Path source, Path temp, Roll.Format format, boolean isRaw) throws IOException {
        long crc;
        if (isRaw) {
            crc = ArwCrop.write(source.toFile(), temp.toFile(), format);
        } else {
            if (!Receipt.completeJpeg(source.toFile())) throw new IOException("Expected 6000×4000 Sony JPEG");
            crc = Crop.write(source.toFile(), temp.toFile(), format);
        }
        if (Crop.checksum(temp.toFile()) != crc) throw new IOException("Crop verification failed for " + source);
    }

    private boolean alreadySaved(Path out, Path candidate) throws IOException {
        if (!Files.exists(out, NOFOLLOW_LINKS)) return false;
        if (!Files.isRegularFile(out, NOFOLLOW_LINKS) || Files.mismatch(candidate, out) != -1)
            throw new IOException("Different file already exists " + out);
        identical++;
        return true;
    }

    private void publish(Path temp, Path out) throws IOException {
        if (Files.size(temp) == 0) throw new IOException("Empty output " + out);
        if (alreadySaved(out, temp)) return;
        Files.createLink(out, temp);
        added++;
        System.out.println("Saved " + out);
    }

    void backup(Path source, Path out) throws IOException {
        if (alreadySaved(out, source)) return;
        Path temp = Files.createTempFile(out.getParent(), ".roll67-", ".tmp");
        try {
            copy(source, temp);
            publish(temp, out);
        } finally { Files.deleteIfExists(temp); }
    }

    // A null format means the camera already cropped the file.
    void photo(Path source, Path out, Roll.Format format) throws IOException {
        String name = out.getFileName().toString();
        boolean isRaw = name.endsWith(".ARW");
        Path temp = null;
        try {
            if (format != null) {
                temp = Files.createTempFile(out.getParent(), ".roll67-", ".ARW");
                crop(source, temp, format, isRaw);
                if (!isRaw || arw) publish(temp, out);
                source = temp;
            } else if (!isRaw || arw) {
                backup(source, out);
                source = out;
            }
            if (isRaw && dng) {
                Path converted = Files.createTempFile(out.getParent(), ".roll67-", ".DNG");
                try {
                    converter.write(source, converted);
                    Crop.flush(converted.toFile());
                    publish(converted, out.resolveSibling(name.substring(0, name.length() - 4) + ".DNG"));
                } finally { Files.deleteIfExists(converted); }
            }
        } finally {
            if (temp != null) Files.deleteIfExists(temp);
        }
    }

    public void close() throws IOException { converter.close(); }
}
