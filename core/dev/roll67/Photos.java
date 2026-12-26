package dev.roll67;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.regex.Pattern;

/** Only Sony DCF folders participate. Count the requested source type, never a sidecar or our own output. */
final class Photos {
    private static final Pattern DIRECTORY = Pattern.compile("[0-9]{3}[A-Za-z0-9_]{5}");
    private static final Pattern JPEG = Pattern.compile("[A-Za-z0-9_]{8}\\.JPG", Pattern.CASE_INSENSITIVE);
    private static final Pattern ARW = Pattern.compile("[A-Za-z0-9_]{8}\\.ARW", Pattern.CASE_INSENSITIVE);
    private final ArrayList<String> paths = new ArrayList<String>();
    private final File dcim;
    long hash;

    Photos(File card, boolean rawOnly) throws IOException {
        Pattern kind = rawOnly ? ARW : JPEG;
        dcim = new File(card, "DCIM");
        if (!dcim.exists()) return;
        for (String folder : list(dcim)) {
            if (!DIRECTORY.matcher(folder).matches()) continue;
            for (String name : list(new File(dcim, folder))) {
                if (!kind.matcher(name).matches()) continue;
                String path = folder + "/" + name;
                hash ^= fingerprint(path);
                paths.add(path);
            }
        }
    }

    private static String[] list(File dir) throws IOException {
        String[] names = dir.list();
        if (names == null) throw new IOException("Cannot read DCIM");
        return names;
    }

    // Order-independent directory fingerprint. Do not depend on FAT timestamps or file order.
    private static long fingerprint(String name) {
        long h = 0xcbf29ce484222325L;
        for (int i = 0; i < name.length(); i++) h = (h ^ name.charAt(i)) * 1099511628211L;
        return h;
    }

    int count() { return paths.size(); }

    File added(Roll r) throws IOException {
        if (count() == r.beforeCount && hash == r.beforeHash) return null;
        if (count() == r.beforeCount + 1) {
            String found = null;
            for (String path : paths) {
                if ((hash ^ r.beforeHash) == fingerprint(path)) {
                    if (found != null) throw new IOException("Ambiguous capture");
                    found = path;
                }
            }
            if (found != null) return new File(dcim, found);
        }
        throw new IOException("DCIM changed. Check card");
    }
}
