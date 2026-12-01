package local.kwikpaste.sogou;

import android.app.Application;
import android.app.KeyguardManager;
import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.SystemClock;
import android.os.ParcelFileDescriptor;
import android.os.PersistableBundle;
import android.os.PowerManager;
import android.os.UserManager;
import android.provider.Settings;
import android.util.AtomicFile;
import android.util.Log;
import io.github.libxposed.api.XposedModule;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.lang.reflect.Method;
import org.json.JSONObject;

public final class ModuleEntry extends XposedModule {
    private static final String TAG = "SogouKwikPaste";
    private static final String TARGET = "com.sohu.inputmethod.sogou";
    private static final String REMOTE = "local.kwikpaste.sogou.REMOTE";
    private static final String RECEIPT = "local.kwikpaste.sogou.RECEIPT";
    private String processName;
    private boolean initialized;

    @Override public void onModuleLoaded(ModuleLoadedParam param) {
        processName = param.getProcessName();
    }

    @Override public void onPackageReady(PackageReadyParam param) {
        if (!TARGET.equals(param.getPackageName()) || !TARGET.equals(processName)) return;
        try {
            Method attach = Application.class.getDeclaredMethod("attach", Context.class);
            hook(attach).setId("sogou_clipboard_attach").setExceptionMode(ExceptionMode.PROTECTIVE)
                    .intercept(chain -> {
                        Object result = chain.proceed();
                        Application application = (Application) chain.getThisObject();
                        if (!initialized && TARGET.equals(application.getPackageName())) {
                            initialized = true;
                            new Sync(application).start(param.getClassLoader());
                            log(Log.INFO, TAG, "in-process clipboard listener started");
                        }
                        return result;
                    });
        } catch (ReflectiveOperationException error) {
            log(Log.ERROR, TAG, "hook setup failed", error);
        }
    }

    private final class Sync {
        private final Context context;
        private final ClipboardManager clipboard;
        private final KeyguardManager keyguard;
        private final UserManager user;
        private final PowerManager power;
        private final File directory;
        private final NativeTransport transport;
        private Handler handler;
        private volatile SharedPreferences prefs;
        private final Handler main = new Handler(Looper.getMainLooper());
        private SogouClipboard sogou;
        private String inserting;
        private long insertDeadline;
        private long lastSystemCopy;
        private String lastSent;
        private long lastSentAt;
        private String applied;
        private boolean connected;
        private boolean reconnect;
        private String lastFailure;
        private long retryAt;

        Sync(Context context) {
            this.context = context;
            clipboard = context.getSystemService(ClipboardManager.class);
            keyguard = context.getSystemService(KeyguardManager.class);
            user = context.getSystemService(UserManager.class);
            power = context.getSystemService(PowerManager.class);
            directory = new File(context.getNoBackupFilesDir(), "local.kwikpaste.sogou/wetype");
            transport = new NativeTransport(directory, getModuleApplicationInfo().nativeLibraryDir);
        }

        void start(ClassLoader loader) {
            HandlerThread thread = new HandlerThread("SogouKwikPaste");
            thread.start();
            handler = new Handler(thread.getLooper());
            clipboard.addPrimaryClipChangedListener(() -> handler.post(this::onCopy));
            try {
                if (context.getPackageManager().getPackageInfo(TARGET, 0).versionCode == SogouClipboard.VERSION) {
                    sogou = new SogouClipboard(ModuleEntry.this, loader, this::captureSogou,
                            text -> handler.post(() -> send(text, true)));
                    log(Log.INFO, TAG, "Sogou clipboard adapter ready");
                }
            } catch (Exception | LinkageError failure) {
                log(Log.WARN, TAG, "Sogou clipboard adapter unavailable: " + failure.getClass().getSimpleName());
            }
            handler.post(this::tick);
        }

        private boolean sharing() {
            if (!power.isInteractive() || !user.isUserUnlocked() || keyguard.isKeyguardLocked()) return false;
            String ime = Settings.Secure.getString(context.getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
            if (ime == null || !ime.startsWith(TARGET + "/")) return false;
            if (prefs == null) prefs = getRemotePreferences(SyncConfig.GROUP);
            return prefs.getBoolean(SyncConfig.READY, false) && prefs.getBoolean(SyncConfig.ENABLED, false);
        }

        private boolean sogouMode() {
            SharedPreferences current = prefs;
            return current != null && SyncConfig.SOGOU.equals(current.getString(SyncConfig.MODE, SyncConfig.SYSTEM));
        }

        private boolean captureSogou() {
            SharedPreferences current = prefs;
            if (current == null || !current.getBoolean(SyncConfig.READY, false)
                    || !current.getBoolean(SyncConfig.ENABLED, false) || !sogouMode()) return false;
            ClipDescription clip = clipboard.getPrimaryClipDescription();
            PersistableBundle flags = clip == null ? null : clip.getExtras();
            return flags == null || (!flags.getBoolean(REMOTE) && !flags.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE));
        }

        private void tick() {
            try {
                if (!sharing()) {
                    if (connected) reconnect = true;
                    return;
                }
                if (android.os.SystemClock.elapsedRealtime() < retryAt) return;
                prepare();
                if (applied != null) {
                    transport.request("ack", "receipt", applied);
                    applied = null;
                }
                JSONObject response = transport.request("poll", null, null);
                String receipt = response.optString("receipt", null);
                String text = response.optString("text", null);
                if (receipt != null && ClipboardRules.eligible(text, false, false) && sharing()) {
                    if (sogouMode()) {
                        if (sogou != null) writeSogouClipboard(text, receipt);
                    } else if (writeSystemClipboard(text, receipt)) {
                        applied = receipt;
                        Log.d(TAG, "remote clipboard written inside IME");
                    }
                }
                markConnected();
            } catch (Exception | LinkageError failure) {
                markFailure("poll", failure);
            } finally {
                handler.postDelayed(this::tick, 2000);
            }
        }

        private void onCopy() {
            try {
                if (!sharing() || sogouMode()) return;
                ClipData data = clipboard.getPrimaryClip();
                if (data == null || data.getItemCount() != 1) return;
                ClipDescription description = data.getDescription();
                if (!description.hasMimeType("text/plain")) return;
                PersistableBundle flags = description.getExtras();
                if (flags != null && (flags.getBoolean(REMOTE) || flags.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE))) return;
                CharSequence raw = data.getItemAt(0).getText();
                String text = raw == null ? null : raw.toString();
                long timestamp = description.getTimestamp();
                if (timestamp > 0 && timestamp == lastSystemCopy) return;
                lastSystemCopy = timestamp;
                send(text, false);
            } catch (Exception | LinkageError failure) {
                markFailure("send", failure);
            }
        }

        private void send(String text, boolean nativeClipboard) {
            try {
                if (!ClipboardRules.eligible(text, false, false) || !sharing() || sogouMode() != nativeClipboard) return;
                if (text.equals(lastSent) && SystemClock.elapsedRealtime() - lastSentAt < 1500) return;
                prepare();
                if (!sharing() || sogouMode() != nativeClipboard) return;
                transport.request("send", "text", text);
                lastSent = text;
                lastSentAt = SystemClock.elapsedRealtime();
                markConnected();
                Log.d(TAG, nativeClipboard ? "Sogou clipboard entry sent" : "outbound clipboard sent inside IME");
            } catch (Exception | LinkageError failure) {
                markFailure("send", failure);
            }
        }

        private void writeSogouClipboard(String text, String receipt) {
            if (inserting != null && SystemClock.elapsedRealtime() < insertDeadline) return;
            inserting = receipt;
            insertDeadline = SystemClock.elapsedRealtime() + 8000;
            main.post(() -> {
                try {
                    if (!sharing() || !sogouMode()) {
                        finishSogouWrite(receipt, false);
                        return;
                    }
                    sogou.put(text, success -> finishSogouWrite(receipt, success));
                } catch (Exception | LinkageError failure) {
                    Log.w(TAG, "Sogou clipboard write failed: " + failure.getClass().getSimpleName());
                    finishSogouWrite(receipt, false);
                }
            });
        }

        private void finishSogouWrite(String receipt, boolean success) {
            handler.post(() -> {
                if (!receipt.equals(inserting)) return;
                inserting = null;
                if (success) {
                    applied = receipt;
                    Log.d(TAG, "remote text committed to Sogou clipboard");
                }
            });
        }

        private boolean writeSystemClipboard(String text, String receipt) {
            ClipDescription current = clipboard.getPrimaryClipDescription();
            if (hasReceipt(current, receipt)) return true;
            ClipData data = ClipData.newPlainText("快贴同步", text);
            PersistableBundle flags = new PersistableBundle();
            flags.putBoolean(REMOTE, true);
            flags.putString(RECEIPT, receipt);
            data.getDescription().setExtras(flags);
            clipboard.setPrimaryClip(data);
            return hasReceipt(clipboard.getPrimaryClipDescription(), receipt);
        }

        private boolean hasReceipt(ClipDescription description, String receipt) {
            if (description == null || description.getExtras() == null) return false;
            return receipt.equals(description.getExtras().getString(RECEIPT));
        }

        private void prepare() throws Exception {
            File file = new File(directory, "identity.json");
            if (!file.isFile()) {
                if (!directory.isDirectory() && !directory.mkdirs()) throw new IOException("无法创建同步目录");
                AtomicFile seed = new AtomicFile(file);
                FileOutputStream output = seed.startWrite();
                try (ParcelFileDescriptor.AutoCloseInputStream input = new ParcelFileDescriptor.AutoCloseInputStream(
                        openRemoteFile(SyncConfig.SEED))) {
                    byte[] buffer = new byte[8192];
                    long total = 0;
                    int count;
                    while ((count = input.read(buffer)) != -1) {
                        total += count;
                        if (total > SyncConfig.MAX_STATE_BYTES) throw new IOException("配对身份文件过大");
                        output.write(buffer, 0, count);
                    }
                    java.util.Arrays.fill(buffer, (byte) 0);
                    if (total == 0) throw new IOException("配对身份文件为空");
                    seed.finishWrite(output);
                    log(Log.INFO, TAG, "paired identity loaded inside IME");
                } catch (Exception failure) {
                    seed.failWrite(output);
                    throw failure;
                }
            }
            if (reconnect) {
                transport.request("reconnect", null, null);
                reconnect = false;
            }
        }

        private void markConnected() {
            if (!connected) log(Log.INFO, TAG, "WeType connected inside IME");
            connected = true;
            lastFailure = null;
            retryAt = 0;
        }

        private void markFailure(String operation, Throwable failure) {
            connected = false;
            reconnect = true;
            retryAt = android.os.SystemClock.elapsedRealtime() + 4000;
            String reason = operation + " " + failure.getClass().getSimpleName();
            if (!reason.equals(lastFailure)) log(Log.WARN, TAG, "WeType in-process failure: " + reason);
            lastFailure = reason;
        }
    }
}
