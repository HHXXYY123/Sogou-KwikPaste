package local.kwikpaste.sogou;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import io.github.libxposed.service.XposedService;
import io.github.libxposed.service.XposedServiceHelper;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONObject;

final class Bridge implements XposedServiceHelper.OnServiceListener {
    private static Bridge instance;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final SharedPreferences settings;
    private final NativeTransport transport;
    private final File identity;
    private volatile XposedService service;
    private volatile SharedPreferences remote;
    private volatile String syncError;

    static synchronized Bridge get(Context context) {
        if (instance == null) instance = new Bridge(context.getApplicationContext());
        return instance;
    }

    private Bridge(Context context) {
        settings = context.getSharedPreferences("bridge", Context.MODE_PRIVATE);
        File directory = new File(context.getFilesDir(), "wetype");
        identity = new File(directory, "identity.json");
        transport = new NativeTransport(directory, context.getApplicationInfo().nativeLibraryDir);
        XposedServiceHelper.registerListener(this);
    }

    @Override public void onServiceBind(XposedService bound) {
        service = bound;
        worker.execute(() -> {
            try {
                remote = bound.getRemotePreferences(SyncConfig.GROUP);
                publishIfPaired();
                syncError = null;
            } catch (Exception | LinkageError error) {
                syncError = "同步设置未写入 LSPosed，请点刷新连接";
            }
        });
    }

    @Override public void onServiceDied(XposedService dead) {
        if (dead == service) {
            service = null;
            remote = null;
        }
    }

    boolean paired() { return settings.getBoolean("paired", false); }
    boolean enabled() { return settings.getBoolean("enabled", false); }
    boolean configurable() { return remote != null; }
    String syncError() { return syncError; }

    boolean usesSogouClipboard() {
        SharedPreferences prefs = remote;
        return prefs != null && SyncConfig.SOGOU.equals(prefs.getString(SyncConfig.MODE, SyncConfig.SYSTEM));
    }

    boolean images() {
        SharedPreferences prefs = remote;
        return prefs != null && prefs.getBoolean(SyncConfig.IMAGES, false);
    }

    void setImages(boolean enabled) {
        SharedPreferences prefs = remote;
        if (prefs == null || !paired()) return;
        try {
            syncError = prefs.edit().putBoolean(SyncConfig.IMAGES, enabled).commit()
                    ? null : "图片同步开关保存失败";
        } catch (RuntimeException failure) {
            syncError = "图片同步开关保存失败";
        }
    }

    void setSogouClipboard(boolean enabled) {
        SharedPreferences prefs = remote;
        if (prefs == null) return;
        try {
            prefs.edit().putString(SyncConfig.MODE, enabled ? SyncConfig.SOGOU : SyncConfig.SYSTEM).apply();
            syncError = null;
        } catch (RuntimeException failure) {
            syncError = "剪贴板切换失败，请重试";
        }
    }

    void setEnabled(boolean candidate) {
        boolean enabled = candidate && paired();
        SharedPreferences prefs = remote;
        if (prefs == null) return;
        try {
            prefs.edit().putBoolean(SyncConfig.ENABLED, enabled).apply();
            settings.edit().putBoolean("enabled", enabled).apply();
        } catch (RuntimeException failure) {
            syncError = "开关写入失败，请重试";
        }
    }

    private void publishIfPaired() throws Exception {
        SharedPreferences prefs = remote;
        XposedService target = service;
        if (!paired() || prefs == null || target == null) return;
        if (!prefs.getBoolean(SyncConfig.READY, false)) {
            if (!identity.isFile() || identity.length() <= 0 || identity.length() > SyncConfig.MAX_STATE_BYTES) {
                throw new IOException("配对身份文件不可用");
            }
            transport.request("close", null, null);
            try (FileInputStream in = new FileInputStream(identity);
                 ParcelFileDescriptor.AutoCloseOutputStream out = new ParcelFileDescriptor.AutoCloseOutputStream(
                         target.openRemoteFile(SyncConfig.SEED))) {
                out.getChannel().truncate(0);
                byte[] buffer = new byte[8192];
                int count;
                while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
                out.getFD().sync();
                java.util.Arrays.fill(buffer, (byte) 0);
            }
            if (!prefs.edit().putBoolean(SyncConfig.ENABLED, enabled())
                    .putBoolean(SyncConfig.READY, true).commit()) {
                throw new IOException("同步身份发布失败");
            }
        }
    }

    interface Reply { void receive(JSONObject result, String error); }

    void request(String op, String key, String value, Reply reply) {
        worker.execute(() -> {
            try {
                JSONObject result;
                if (op.equals("status") && paired()) {
                    if (remote == null) throw new IOException("正在等待 LSPosed 连接");
                    publishIfPaired();
                    result = new JSONObject().put("paired", true);
                    String peer = settings.getString("peer", "");
                    if (!peer.isEmpty()) result.put("peers", new org.json.JSONArray().put(peer));
                } else {
                    if (paired()) throw new IOException("当前身份已配对");
                    if (service == null) throw new IOException("正在等待 LSPosed 连接");
                    result = transport.request(op, key, value);
                    if ((op.equals("status") || op.equals("confirm")) && result.optBoolean("paired")) {
                        var peers = result.optJSONArray("peers");
                        settings.edit().putBoolean("paired", true)
                                .putString("peer", peers == null ? "" : peers.optString(0)).commit();
                        publishIfPaired();
                    }
                }
                syncError = null;
                main.post(() -> reply.receive(result, null));
            } catch (Exception | LinkageError error) {
                String message = error.getMessage();
                main.post(() -> reply.receive(null, message == null ? "同步组件出错" : message));
            }
        });
    }
}
