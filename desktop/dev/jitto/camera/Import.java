package dev.jitto.camera;

import java.io.File;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

/** Read only frames linked by Jitto Camera or a single explicitly selected original. */
public final class Import {
    private static final Pattern FRAME = Pattern.compile("F(0[1-9]|10)[.](JTO|SRC)");
    private static final Pattern ROLL = Pattern.compile("R[0-9]{7}");
    private final PhotoStore store;
    private int failed;

    private Import(PhotoStore store) {
        this.store = store;
    }

    private void linked(Path root, Path record, Path roll) throws IOException {
        Receipt shot = Receipt.read(record.toFile(), root.toFile());
        String name = record.getFileName().toString(), stem = name.substring(0, 3);
        boolean deferred = name.endsWith(".JTO");
        Path backup = store.archive ? store.directory(Path.of("Originals").resolve(roll)) : null;
        Path album = store.directory(roll);
        List<Path> outputs = new ArrayList<>();
        for (File original : shot.sources) {
            if (store.archive) outputs.add(backup.resolve(stem + "-" + original.getName()));
            if (!deferred) {
                Path crop = record.resolveSibling(stem + extension(original));
                if (!Files.isRegularFile(crop, NOFOLLOW_LINKS)) throw new IOException("Missing camera crop " + crop);
            }
            outputs.addAll(products(album, stem, extension(original)));
        }
        if (store.archive) outputs.add(backup.resolve(name));
        Path cacheDir = store.archive ? backup : album;
        String receipt = HexFormat.of().formatHex(Files.readAllBytes(record));
        FrameIndex index = new FrameIndex(cacheDir, name, receipt, outputs);
        if (index.matches()) {
            store.identical += outputs.size();
            return;
        }

        for (File original : shot.sources) {
            Path source = original.toPath();
            if (store.archive) {
                Path copy = backup.resolve(stem + "-" + original.getName());
                store.backup(source, copy);
                source = copy;
            }
            String file = stem + extension(original);
            store.photo(deferred ? source : record.resolveSibling(file), album.resolve(file), deferred);
        }
        if (store.archive) store.backup(record, backup.resolve(name));
        index.save();
    }

    private static String extension(File source) {
        return source.getName().substring(8).toUpperCase(Locale.US);
    }

    private List<Path> products(Path album, String stem, String ext) {
        if (ext.equals(".JPG")) return List.of(album.resolve(stem + ext));
        List<Path> outputs = new ArrayList<>();
        if (store.arw) outputs.add(album.resolve(stem + ".ARW"));
        if (store.dng) outputs.add(album.resolve(stem + ".DNG"));
        return outputs;
    }

    private void card(Path root) throws IOException {
        Path rolls = root.resolve("JITTO");
        if (!Files.isDirectory(rolls, NOFOLLOW_LINKS)) throw new IOException("Expected a JITTO folder");
        try (DirectoryStream<Path> folders = Files.newDirectoryStream(rolls)) {
            for (Path dir : folders) {
                Path roll = dir.getFileName();
                if (!ROLL.matcher(roll.toString()).matches() || !Files.isDirectory(dir, NOFOLLOW_LINKS)) continue;
                try (DirectoryStream<Path> frames = Files.newDirectoryStream(dir)) {
                    for (Path frame : frames) {
                        String file = frame.getFileName().toString();
                        if (!FRAME.matcher(file).matches() || !Files.isRegularFile(frame, NOFOLLOW_LINKS)) continue;
                        try {
                            linked(root, frame, roll);
                        } catch (IOException e) {
                            failed++;
                            System.err.println("Check " + frame + " — " + e.getMessage());
                        }
                    }
                }
            }
        }
    }

    private void run(Path source, boolean card) throws IOException {
        if (card) card(source);
        else {
            String file = source.getFileName().toString().toUpperCase(Locale.US);
            if (!file.endsWith(".ARW") && !file.endsWith(".JPG")) throw new IOException("Choose an original ARW or JPG");
            store.photo(source, store.directory(Path.of("")).resolve(file), true);
        }
        System.out.printf("%d saved, %d identical, %d failed%n", store.added, store.identical, failed);
        if (failed != 0) throw new IOException("Some frames could not be imported");
        if (store.added + store.identical == 0) throw new IOException("No Jitto Camera frames found");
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
        if (card && (Files.isDirectory(out.resolve("DCIM")) || Files.isDirectory(out.resolve("JITTO"))))
            throw new IOException("Choose a photo library outside any camera card");
        if (out.startsWith(root)) throw new IOException("Choose a destination outside the source");
        try (PhotoStore store = new PhotoStore(out)) {
            new Import(store).run(source, card);
        }
    }
}
