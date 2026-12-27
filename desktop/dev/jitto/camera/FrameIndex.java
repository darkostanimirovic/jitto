package dev.jitto.camera;

import java.io.IOException;
import java.nio.file.*;
import java.util.List;

/** A cache hit requires both the original identity and the requested local files to match. */
record FrameIndex(Path marker, String identity, List<Path> files) {
    FrameIndex(Path folder, String name, String identity, List<Path> files) {
        this(folder.resolve("." + name + ".jitto.verified"), "Jitto " + identity + "\n", files);
    }

    boolean matches() throws IOException {
        if (!Files.isRegularFile(marker, LinkOption.NOFOLLOW_LINKS) || Files.size(marker) > 1024) return false;
        String stored = Files.readString(marker);
        if (!stored.startsWith(identity)) return false;
        return stored.equals(snapshot());
    }

    private String snapshot() throws IOException {
        StringBuilder record = new StringBuilder(identity);
        for (Path path : files) {
            if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) return null;
            record.append(path.getFileName()).append(' ').append(Files.size(path))
                  .append(' ').append(Crop.checksum(path.toFile())).append('\n');
        }
        return record.toString();
    }

    void save() throws IOException {
        String record = snapshot();
        if (record == null) throw new IOException("Incomplete local files");
        if (Files.exists(marker, LinkOption.NOFOLLOW_LINKS)
                && (!Files.isRegularFile(marker, LinkOption.NOFOLLOW_LINKS) || Files.size(marker) > 1024
                    || !Files.readString(marker).startsWith(identity))) return;
        Path temp = Files.createTempFile(marker.getParent(), ".jitto-", ".tmp");
        try {
            Files.writeString(temp, record);
            Files.move(temp, marker, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } finally { Files.deleteIfExists(temp); }
    }
}
