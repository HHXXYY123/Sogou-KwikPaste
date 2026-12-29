package local.kwikpaste.sogou;

import android.app.Application;
import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.Network;
import android.os.Build;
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
                            new Sync(application).start(param.getClassLoader());
                            initialized = true;
                            log(Log.INFO, TAG, "in-process clipboard listener started; recovery v2");
                        }
                        return result;
                    });
        } catch (ReflectiveOperationException error) {
            log(Log.ERROR, TAG, "hook setup failed", error);
        }
    }

    private final class Sync {
        private final Context context;
        private volatile ClipboardManager clipboard;
        private File directory;
        private NativeTransport transport;
        private Handler handler;
        private final Handler main = new Handler(Looper.getMainLooper());
        private SogouClipboard sogou;
        private SogouCandidate candidate;
        private final SyncRecovery link = new SyncRecovery();
        private final InboundReceipt inbound = new InboundReceipt();
        private final Runnable ticker = this::tick;
        private String pendingText;
        private ImageCandidate imageCandidate;
        private ImageFiles images;
        private ImageFiles.Picture pendingImage;
        private long lastPrune;
        private int imageAttempts;
        private boolean listening;
        private boolean paused = true;
        private boolean adapterWarning;
        private long lastSystemCopy;
        private String lastSent;
        private long lastSentAt;
        private boolean connected;
        private String lastFailure;

        Sync(Context context) {
            this.context = context;
        }

        void start(ClassLoader loader) {
            HandlerThread thread = new HandlerThread("SogouKwikPaste");
            thread.start();
            handler = new Handler(thread.getLooper());

            try {
                sogou = new SogouClipboard(ModuleEntry.this, loader, this::captureSogou,
                        text -> handler.post(() -> send(text, true)));
                log(Log.INFO, TAG, "Sogou clipboard adapter ready");
            } catch (Exception | LinkageError failure) {
                log(Log.WARN, TAG, "Sogou clipboard adapter unavailable: " + failure.getClass().getSimpleName());
            }
            try {
                candidate = new SogouCandidate(ModuleEntry.this, loader, task -> main.post(task),
                        System::currentTimeMillis, () -> sharing() && sogouMode(),
                        message -> log(Log.WARN, TAG, message));
                log(Log.INFO, TAG, "Sogou candidate hooks ready");
            } catch (Exception | LinkageError failure) {
                log(Log.WARN, TAG, "Sogou candidate unavailable: " + failure.getClass().getSimpleName());
            }
            try {
                if (candidate != null) {
                    imageCandidate = new ImageCandidate(loader);
                    log(Log.INFO, TAG, "Sogou native image adapter ready v0.3.2");
                }
            } catch (Exception | LinkageError failure) {
                log(Log.WARN, TAG, "image candidate unavailable: " + failure.getClass().getSimpleName());
            }
            handler.post(() -> {
                observeRecoveryEvents();
                schedule(0);
            });
        }

        private void schedule(long delay) {
            handler.removeCallbacks(ticker);
            handler.postDelayed(ticker, delay);
        }

        private void resumeSoon() {
            link.wake();
            schedule(250);
        }

        private void pause() {
            paused = true;
            link.pause();
            pendingText = null;
            pendingImage = null;
            if (candidate != null) candidate.discard();
            inbound.reopened();
            lastSent = null;
        }

        private void observeRecoveryEvents() {
            try {
                IntentFilter events = new IntentFilter(Intent.ACTION_USER_UNLOCKED);
                events.addAction(Intent.ACTION_USER_PRESENT);
                events.addAction(Intent.ACTION_SCREEN_ON);
                events.addAction(Intent.ACTION_SCREEN_OFF);
                BroadcastReceiver receiver = new BroadcastReceiver() {
                    @Override public void onReceive(Context c, Intent intent) {
                        if (Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) pause();
                        else resumeSoon();
                    }
                };
                if (Build.VERSION.SDK_INT >= 33) {
                    context.registerReceiver(receiver, events, null, handler, Context.RECEIVER_NOT_EXPORTED);
                } else {
                    context.registerReceiver(receiver, events, null, handler);
                }
            } catch (RuntimeException failure) {
                log(Log.WARN, TAG, "wake events unavailable; using periodic checks");
            }
            try {
                ConnectivityManager manager = context.getSystemService(ConnectivityManager.class);
                manager.registerDefaultNetworkCallback(new ConnectivityManager.NetworkCallback() {
                    @Override public void onAvailable(Network network) { resumeSoon(); }
                    @Override public void onLost(Network network) { link.pause(); }
                }, handler);
            } catch (RuntimeException failure) {
                // Permissions belong to the host IME. Recovery must not require this callback.
                log(Log.WARN, TAG, "network events unavailable; using periodic checks");
            }
        }

        private boolean unlocked() {
            return context.getSystemService(UserManager.class).isUserUnlocked()
                    && context.getSystemService(PowerManager.class).isInteractive()
                    && !context.getSystemService(KeyguardManager.class).isKeyguardLocked();
        }

        private boolean sharing() {
            if (!unlocked()) return false;
            String ime = Settings.Secure.getString(context.getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
            if (ime == null || !ime.startsWith(TARGET + "/")) return false;
            SharedPreferences prefs = getRemotePreferences(SyncConfig.GROUP);
            return prefs.getBoolean(SyncConfig.READY, false) && prefs.getBoolean(SyncConfig.ENABLED, false);
        }

        private boolean sogouMode() {
            return SyncConfig.SOGOU.equals(getRemotePreferences(SyncConfig.GROUP)
                    .getString(SyncConfig.MODE, SyncConfig.SYSTEM));
        }

        private boolean imagesEnabled() {
            return getRemotePreferences(SyncConfig.GROUP).getBoolean(SyncConfig.IMAGES, false);
        }

        private boolean captureSogou() {
            if (sogou == null || clipboard == null || !sharing() || !sogouMode()) return false;
            ClipDescription clip = clipboard.getPrimaryClipDescription();
            if (clip != null && clip.hasMimeType("image/*")) return false;
            PersistableBundle flags = clip == null ? null : clip.getExtras();
            return flags == null || (!flags.getBoolean(REMOTE) && !flags.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE));
        }

        private void tick() {
            try {
                long now = SystemClock.elapsedRealtime();
                if (images == null && unlocked()) images = new ImageFiles(context);
                if (images != null && (lastPrune == 0 || now - lastPrune >= 60000)) {
                    images.prune();
                    lastPrune = now;
                }
                if (!sharing()) {
                    if (!paused) pause();
                    return;
                }
                if (candidate != null && (!imagesEnabled() || !sogouMode())) candidate.discardImage();
                if (paused) {
                    paused = false;
                    link.wake();
                }
                if (!link.ready(SystemClock.elapsedRealtime())) return;
                if (clipboard == null) clipboard = context.getSystemService(ClipboardManager.class);
                if (!listening) {
                    try {
                        clipboard.addPrimaryClipChangedListener(() -> handler.post(this::onCopy));
                        listening = true;
                    } catch (RuntimeException failure) {
                        if (!sogouMode()) throw failure;
                    }
                }
                if (sogouMode() && sogou == null) {
                    if (!adapterWarning) log(Log.WARN, TAG, "unsupported Sogou clipboard; system clipboard unchanged");
                    adapterWarning = true;
                    return;
                }
                prepare();
                acknowledge();
                if (inbound.canPoll()) {
                    JSONObject response = transport.request("poll", null, null);
                    markConnected();
                    String receipt = response.optString("receipt", null);
                    String text = response.optString("text", null);
                    if (receipt == null) return;
                    if (!inbound.received(receipt)) { acknowledge(); return; }
                    if (response.has("image")) {
                        if (!sharing()) { pause(); return; }
                        if (!imagesEnabled() || (sogouMode() && imageCandidate == null)) {
                            skipImage();
                            return;
                        }
                        try {
                            pendingImage = images.incoming(directory, response.getString("image"));
                            imageAttempts = 0;
                        } catch (Exception | LinkageError error) {
                            log(Log.WARN, TAG, "image unavailable: " + error.getClass().getSimpleName());
                            skipImage();
                            return;
                        }
                    } else {
                        if (!ClipboardRules.eligible(text, false, false)) throw new IOException("invalid clipboard response");
                        pendingText = text;
                    }
                }
                if (!sharing()) { pause(); return; }
                if (inbound.due(SystemClock.elapsedRealtime())) deliver();
            } catch (Exception | LinkageError failure) {
                markFailure("poll", failure);
            } finally {
                schedule(2000);
            }
        }

        private void acknowledge() throws Exception {
            String receipt = inbound.ack();
            if (receipt == null) return;
            transport.request("ack", "receipt", receipt);
            inbound.acknowledged();
            pendingText = null;
            pendingImage = null;
        }

        private void onCopy() {
            try {
                if (!sharing()) return;
                if (sogouMode() && !imagesEnabled()) return;
                ClipData data = clipboard.getPrimaryClip();
                if (data == null || data.getItemCount() != 1) return;
                ClipDescription description = data.getDescription();
                PersistableBundle flags = description.getExtras();
                if (flags != null && (flags.getBoolean(REMOTE) || flags.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE))) return;
                if (candidate != null) candidate.discardImage();
                if (description.hasMimeType("image/*") || data.getItemAt(0).getUri() != null) {
                    android.net.Uri uri = data.getItemAt(0).getUri();
                    if (uri == null || !description.hasMimeType("image/*")
                            || !ImageRules.eligible(imagesEnabled(), false, false, data.getItemCount(),
                            uri.getScheme(), uri.getAuthority(), TARGET)) return;
                    long timestamp = description.getTimestamp();
                    if (timestamp > 0 && timestamp == lastSystemCopy) return;
                    lastSystemCopy = timestamp;
                    sendImage(uri, timestamp);
                    return;
                }
                if (sogouMode() || !description.hasMimeType("text/plain")) return;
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

        private void sendImage(android.net.Uri uri, long timestamp) throws Exception {
            File staged;
            try {
                staged = images.outbound(uri);
            } catch (Exception failure) {
                log(Log.WARN, TAG, "local image skipped: " + failure.getClass().getSimpleName());
                return;
            }
            try {
                link.ready(SystemClock.elapsedRealtime());
                prepare();
                if (!sharing() || !imagesEnabled()) return;
                ClipDescription current = clipboard.getPrimaryClipDescription();
                if (current == null || current.getTimestamp() != timestamp) return;
                transport.request("send_image", "path", staged.getPath());
                markConnected();
                Log.d(TAG, "image sent");
            } finally {
                staged.delete();
            }
        }

        private void send(String text, boolean nativeClipboard) {
            try {
                if (!ClipboardRules.eligible(text, false, false) || !sharing() || sogouMode() != nativeClipboard) return;
                if (text.equals(lastSent) && SystemClock.elapsedRealtime() - lastSentAt < 1500) return;
                link.ready(SystemClock.elapsedRealtime()); // also detect long sleep before the next tick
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

        private void skipImage() {
            // A disabled or unreadable item must not permanently block subsequent text.
            inbound.committed(inbound.begin(SystemClock.elapsedRealtime()));
            pendingImage = null;
            schedule(0);
        }

        private void deliver() {
            if (pendingImage != null) {
                if (!imagesEnabled() || (sogouMode() && imageCandidate == null)) { skipImage(); return; }
                long now = SystemClock.elapsedRealtime();
                long attempt = inbound.begin(now);
                boolean nativeMode = sogouMode();
                boolean ready = nativeMode;
                if (!nativeMode) {
                    try { ready = writeImage(pendingImage, inbound.pending()); }
                    catch (RuntimeException ignored) { ready = false; }
                }
                if (!ready) {
                    inbound.failed(attempt, now);
                    if (++imageAttempts >= 3) {
                        log(Log.WARN, TAG, "image clipboard unavailable");
                        skipImage();
                    }
                } else if (inbound.committed(attempt)) {
                    if (nativeMode) {
                        ImageFiles.Picture picture = pendingImage;
                        candidate.image(() -> !imagesEnabled() || imageCandidate.offer(picture.clip()));
                    }
                    pendingImage = null;
                    Log.d(TAG, "image received");
                    schedule(0);
                }
                return;
            }
            long attempt = inbound.begin(SystemClock.elapsedRealtime());
            String text = pendingText;
            if (!sogouMode()) {
                finishWrite(attempt, writeSystemClipboard(text, inbound.pending()));
                return;
            }
            main.post(() -> {
                try {
                    if (!inbound.current(attempt)) return;
                    if (!sharing() || !sogouMode()) {
                        handler.post(() -> finishWrite(attempt, false));
                        return;
                    }
                    sogou.put(text, success -> handler.post(() -> finishWrite(attempt, success)));
                } catch (Exception | LinkageError failure) {
                    Log.w(TAG, "Sogou clipboard write failed: " + failure.getClass().getSimpleName());
                    handler.post(() -> finishWrite(attempt, false));
                }
            });
        }

        private void finishWrite(long attempt, boolean success) {
            if (!success) inbound.failed(attempt, SystemClock.elapsedRealtime());
            else if (inbound.committed(attempt)) {
                String committedText = pendingText;
                pendingText = null;
                try {
                    if (candidate != null && sogouMode()) candidate.committed(committedText);
                } catch (Exception | LinkageError failure) {
                    log(Log.WARN, TAG, "Sogou candidate unavailable: " + failure.getClass().getSimpleName());
                }
                Log.d(TAG, "remote clipboard committed inside IME");
                schedule(0);
            }
        }

        private boolean writeSystemClipboard(String text, String receipt) {
            ClipDescription current = clipboard.getPrimaryClipDescription();
            if (hasReceipt(current, receipt)) return true;
            ClipData data = ClipData.newPlainText("快贴同步", text);
            return writeClip(data, receipt);
        }

        private boolean writeImage(ImageFiles.Picture picture, String receipt) {
            return hasReceipt(clipboard.getPrimaryClipDescription(), receipt) || writeClip(picture.clip(), receipt);
        }

        private boolean writeClip(ClipData data, String receipt) {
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
            if (transport == null) {
                File storage = context.getNoBackupFilesDir();
                if (storage == null) throw new IOException("storage unavailable");
                directory = new File(storage, "local.kwikpaste.sogou/wetype");
                transport = new NativeTransport(directory, getModuleApplicationInfo().nativeLibraryDir);
            }
            if (link.needsClose()) {
                // reconnect() reuses the HTTP pool and receive cursor. Drop the client, not its identity.
                transport.request("close", null, null);
                inbound.reopened();
                pendingText = null;
                pendingImage = null;
                link.closed();
                connected = false;
            }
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
        }

        private void markConnected() {
            if (!connected) log(Log.INFO, TAG, "WeType connected inside IME");
            connected = true;
            lastFailure = null;
            link.success(SystemClock.elapsedRealtime());
        }

        private void markFailure(String operation, Throwable failure) {
            connected = false;
            link.failure(SystemClock.elapsedRealtime());
            String reason = operation + " " + failure.getClass().getSimpleName();
            if (!reason.equals(lastFailure)) log(Log.WARN, TAG, "WeType in-process failure: " + reason);
            lastFailure = reason;
        }
    }
}
