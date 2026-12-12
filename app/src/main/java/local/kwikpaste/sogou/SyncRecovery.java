package local.kwikpaste.sogou;

/** Owned by the IME worker. All times use elapsedRealtime, including sleep. */
final class SyncRecovery {
    private long retryAt;
    private long lastSuccess = -1;
    private int failures;
    private boolean reset;

    boolean ready(long now) {
        if (lastSuccess >= 0 && now - lastSuccess >= 60_000) reset = true;
        return now >= retryAt;
    }

    void success(long now) {
        lastSuccess = now;
        failures = 0;
        retryAt = 0;
    }

    void failure(long now) {
        reset = true;
        retryAt = now + Math.min(30_000L, 2000L << failures);
        failures = Math.min(4, failures + 1);
    }

    void pause() {
        if (lastSuccess >= 0) reset = true;
    }

    void wake() {
        pause();
        retryAt = 0;
        failures = 0;
    }

    boolean needsClose() { return reset; }

    void closed() {
        reset = false;
        lastSuccess = -1;
    }
}