package local.kwikpaste.sogou;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;

final class NativeTransport {
    private static boolean loaded;
    private final File directory;
    private final String libraryDirectory;

    NativeTransport(File directory, String libraryDirectory) {
        this.directory = directory;
        this.libraryDirectory = libraryDirectory;
    }

    private static synchronized void ensureLoaded(String libraryDirectory) {
        if (loaded) return;
        System.load(new File(libraryDirectory, "libwetype_jni.so").getAbsolutePath());
        loaded = true;
    }

    JSONObject request(String op, String key, String value) throws Exception {
        ensureLoaded(libraryDirectory);
        JSONObject command = new JSONObject().put("op", op);
        if (key != null) command.put(key, value);
        byte[] response = dispatch(directory.getAbsolutePath(),
                command.toString().getBytes(StandardCharsets.UTF_8));
        if (response == null) throw new IOException("同步组件未响应");
        JSONObject reply = new JSONObject(new String(response, StandardCharsets.UTF_8));
        if (!reply.optBoolean("ok")) throw new IOException(reply.optString("error", "同步失败"));
        return reply;
    }

    private static native byte[] dispatch(String directory, byte[] command);
}
