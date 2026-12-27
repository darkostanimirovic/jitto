package dev.jitto.camera;

import com.sun.management.ThreadMXBean;
import java.io.File;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Arrays;
import java.util.Locale;

/**
 * Host-only directory scan benchmark. It creates empty files and never needs a real card.
 * Run scripts/test.sh, then:
 * javac -cp build/test -d build/test tests/MeasureCard.java
 * java -Xmx24m -Djava.library.path=build/host -cp build/test dev.jitto.camera.MeasureCard
 */
public final class MeasureCard {
    private static final int RUNS = 31;
    private static final ThreadMXBean ALLOC = (ThreadMXBean)ManagementFactory.getThreadMXBean();
    private static final Session.Clock CLOCK = new Session.Clock() {
        public int day() { return 20270112; }
        public long now() { return 1800000000000L; }
    };

    private static long allocated() {
        return ALLOC.getThreadAllocatedBytes(Thread.currentThread().getId());
    }

    private static final class Samples {
        final long[] duration = new long[RUNS], memory = new long[RUNS];
        long start, bytes;

        void begin() { bytes = allocated(); start = System.nanoTime(); }
        void end(int i) {
            duration[i] = System.nanoTime() - start;
            memory[i] = allocated() - bytes;
        }

        void report(String operation) {
            Arrays.sort(duration);
            Arrays.sort(memory);
            System.out.printf(Locale.US, "%s median %.2f ms, %,d bytes allocated%n",
                    operation, duration[RUNS / 2] / 1e6, memory[RUNS / 2]);
        }
    }

    private static void benchmark(Path card) throws IOException {
        for (int i = 100; i < 108; i++) {
            Path dir = Files.createDirectories(card.resolve("DCIM/" + i + "MSDCF"));
            for (int j = 0; j < 1000; j++) {
                String stem = "DSC0" + (1000 + j);
                Files.createFile(dir.resolve(stem + ".ARW"));
                Files.createFile(dir.resolve(stem + ".JPG"));
            }
        }
        File root = card.toFile();
        Path pending = card.resolve("DCIM/100MSDCF/DSC99999.JPG");
        Samples mount = new Samples(), scan = new Samples();
        for (int i = 0; i < 5; i++) new Session(root, CLOCK);
        for (int i = 0; i < RUNS; i++) {
            mount.begin();
            Session session = new Session(root, CLOCK);
            mount.end(i);
            long id = session.reserve(false, true);
            Files.createFile(pending);
            scan.begin();
            boolean counted = session.finish(id);
            scan.end(i);
            if (counted || session.state().beforeCount != 8000)
                throw new AssertionError("Invalid DCF inventory or empty capture accepted");
            Files.delete(pending);
            session.cancelEmpty(id);
        }
        System.out.println("8,000 RAW+JPEG pairs, " + RUNS + " runs on the build filesystem");
        mount.report("Open roll");
        scan.report("Find one new entry");
    }

    public static void main(String[] args) throws IOException {
        if (!ALLOC.isThreadAllocatedMemorySupported())
            throw new UnsupportedOperationException("Use a HotSpot JDK with per-thread allocation counters");
        ALLOC.setThreadAllocatedMemoryEnabled(true);
        Path card = Files.createTempDirectory(Paths.get("build"), "scan-");
        try {
            benchmark(card);
        } finally {
            Files.walkFileTree(card, new SimpleFileVisitor<Path>() {
                @Override public FileVisitResult visitFile(Path path, BasicFileAttributes attrs) throws IOException {
                    Files.delete(path);
                    return FileVisitResult.CONTINUE;
                }
                @Override public FileVisitResult postVisitDirectory(Path dir, IOException failure) throws IOException {
                    if (failure != null) throw failure;
                    Files.delete(dir);
                    return FileVisitResult.CONTINUE;
                }
            });
        }
    }
}
