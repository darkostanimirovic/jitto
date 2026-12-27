package dev.jitto.camera;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;

/** A card inventory retains only the journal fingerprint and the one newly matched file. */
final class Photos {
    private static final long OFFSET = 0xcbf29ce484222325L, PRIME = 1099511628211L;
    final int count;
    final long hash;
    final File added;

    Photos(File card, boolean rawOnly, Roll before) throws IOException {
        this(card, rawOnly, before, null);
    }

    Photos(File card, boolean rawOnly, Roll before, File prior) throws IOException {
        File dcim = new File(card, "DCIM");
        String extension = rawOnly ? ".ARW" : ".JPG";
        // File.list() already supplies the names. Keep them only until a pending
        // ticket can be matched, without constructing full paths for every file.
        ArrayList<Folder> folders = before == null ? null : new ArrayList<Folder>();
        int size = 0;
        long aggregate = 0;
        if (dcim.exists()) for (String folder : list(dcim)) {
            if (!directory(folder)) continue;
            Folder entries = new Folder(new File(dcim, folder), folder);
            for (int i = 0; i < entries.names.length; i++) {
                String name = entries.names[i];
                if (name.length() == 12 && name.regionMatches(true, 8, extension, 0, 4)
                        && validStem(name, 0)) {
                    aggregate ^= fingerprint(entries.prefix, name);
                    size++;
                } else entries.names[i] = null;
            }
            if (folders != null) folders.add(entries);
        }
        count = size;
        hash = aggregate;
        if (before == null || (count == before.beforeCount && hash == before.beforeHash)) {
            added = null;
            return;
        }
        int extra = count - before.beforeCount;
        long expected = hash ^ before.beforeHash;
        if (prior != null && extra == 2) {
            expected ^= fingerprint(OFFSET, prior.getParentFile().getName() + "/" + prior.getName());
        } else if (extra != 1) throw new Unmatched();
        File match = null;
        for (Folder entries : folders) {
            for (String name : entries.names) {
                if (name == null || fingerprint(entries.prefix, name) != expected) continue;
                if (match != null) throw new Unmatched();
                match = new File(entries.directory, name);
            }
        }
        if (match == null || (extra == 2 && match.equals(prior))) throw new Unmatched();
        // An interrupted release with only the previous RAW present has no new file.
        added = match.equals(prior) ? null : match;
    }

    static final class Unmatched extends IOException {
        Unmatched() { super("Cannot match photo to shot"); }
    }

    private static final class Folder {
        final File directory;
        final String[] names;
        final long prefix;
        Folder(File directory, String folder) throws IOException {
            this.directory = directory;
            names = list(directory);
            // Exactly the same FNV-1a input as the original "folder/name" path.
            prefix = (fingerprint(OFFSET, folder) ^ '/') * PRIME;
        }
    }

    private static String[] list(File dir) throws IOException {
        String[] names = dir.list();
        if (names == null) throw new IOException("Cannot read DCIM");
        return names;
    }

    private static boolean directory(String name) {
        if (name.length() != 8) return false;
        for (int i = 0; i < 3; i++) {
            char c = name.charAt(i);
            if (c < '0' || c > '9') return false;
        }
        return validStem(name, 3);
    }

    private static boolean validStem(String name, int start) {
        for (int i = start; i < 8; i++) {
            char c = name.charAt(i);
            if (c != '_' && (c < '0' || c > '9') && (c < 'A' || c > 'Z') && (c < 'a' || c > 'z'))
                return false;
        }
        return true;
    }

    private static long fingerprint(long h, String name) {
        for (int i = 0; i < name.length(); i++) h = (h ^ name.charAt(i)) * PRIME;
        return h;
    }
}
