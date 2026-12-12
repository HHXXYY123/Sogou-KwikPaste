package local.kwikpaste.sogou;

/** poll_clipboard_once emits each pending receipt only once per SDK client. */
final class InboundReceipt {
    private String pending;
    private String written;
    private long nextAttempt;
    private volatile long generation;

    boolean canPoll() { return pending == null; }

    boolean received(String id) {
        pending = id;
        nextAttempt = 0;
        if (id.equals(written)) return false;
        written = null;
        return true;
    }

    boolean due(long now) {
        return pending != null && written == null && now >= nextAttempt;
    }

    long begin(long now) {
        nextAttempt = now + 8000;
        return ++generation;
    }

    boolean current(long attempt) { return attempt == generation; }

    void failed(long attempt, long now) {
        if (!current(attempt)) return;
        generation++;
        nextAttempt = now + 2000;
    }

    boolean committed(long attempt) {
        if (!current(attempt) || pending == null) return false;
        generation++;
        written = pending;
        return true;
    }

    String pending() { return pending; }
    String ack() { return pending == null ? null : written; }

    void reopened() {
        // The old Worker lost its opaque ReceivedId. Poll again before sending ack.
        generation++;
        pending = null;
        nextAttempt = 0;
    }

    void acknowledged() {
        reopened();
        written = null;
    }
}