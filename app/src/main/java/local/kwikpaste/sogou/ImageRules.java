package local.kwikpaste.sogou;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** No URI, clipboard payload or receipt identifiers are logged. */
final class ImageRules {
    static final int LIMIT = 16 * 1024 * 1024;
    static final long TTL = 60L * 60 * 1000;
    static final String FOLDER = "kwp-images";

    static boolean validBounds(int width, int height) {
        return width > 0 && height > 0 && width <= 16384 && height <= 16384
                && (long) width * height <= 48_000_000;
    }

    static boolean eligible(boolean enabled, boolean remote, boolean sensitive, int count,
                            String scheme, String authority, String host) {
        return enabled && !remote && !sensitive && count == 1 && "content".equals(scheme)
                && authority != null && !authority.isEmpty() && !authority.contains("@")
                && !authority.startsWith(host + ".") && !authority.equals(host);
    }

    static File source(File directory, String path) throws IOException {
        File file = new File(path);
        if (!file.isAbsolute() || !file.equals(file.getCanonicalFile())
                || !new File(directory, "cache").getCanonicalFile().equals(file.getParentFile())
                || !file.getName().endsWith(".image") || !file.isFile()) {
            throw new IOException("invalid image cache");
        }
        return file;
    }

    static void copy(InputStream in, OutputStream out) throws IOException {
        if (in == null) throw new IOException("unavailable image");
        byte[] buffer = new byte[32768];
        int total = 0;
        for (int n; (n = in.read(buffer)) != -1;) {
            if (n <= 0 || (total += n) > LIMIT) throw new IOException("invalid image size");
            out.write(buffer, 0, n);
        }
        if (total == 0) throw new IOException("empty image");
    }

    static void prune(File directory, long now) {
        File[] files = directory.listFiles();
        if (files == null) return;
        java.util.Arrays.sort(files, (a,b) -> Long.compare(b.lastModified(), a.lastModified()));
        long bytes = 0;
        for (File file : files) {
            if (!file.isFile()) continue;
            long age = now - file.lastModified();
            if (file.getName().endsWith(".part")) {
                if (age > 120000 || age < 0) file.delete();
            } else if (age >= TTL || age < 0 || (bytes += file.length()) > 4L * LIMIT) {
                file.delete();
            }
        }
    }
}
