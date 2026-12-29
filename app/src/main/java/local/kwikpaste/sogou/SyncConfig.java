package local.kwikpaste.sogou;

final class SyncConfig {
    static final String GROUP = "sync-runtime-v1";
    static final String SEED = "wetype-identity-v1.json";
    static final String READY = "identity_ready";
    static final String IMAGES = "sync_images";
    static final String ENABLED = "enabled";
    static final String MODE = "clipboard_mode";
    static final String SYSTEM = "system";
    static final String SOGOU = "sogou";
    static final int MAX_STATE_BYTES = 8 * 1024 * 1024;

    private SyncConfig() {}
}
