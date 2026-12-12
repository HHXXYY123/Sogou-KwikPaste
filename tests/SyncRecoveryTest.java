package local.kwikpaste.sogou;

final class SyncRecoveryTest {
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        SyncRecovery link = new SyncRecovery();
        check(link.ready(0) && !link.needsClose(), "cold start");
        link.success(100);
        link.failure(200);
        check(!link.ready(300) && link.needsClose(), "avoid hot retries");
        link.wake();
        check(link.ready(301) && link.needsClose(), "network change beats backoff");
        link.closed();
        link.success(350);
        check(!link.needsClose(), "fresh transport reused");
        link.pause();
        link.pause();
        check(link.needsClose(), "locked to unlocked");
        link.closed();
        link.success(1000);
        check(link.ready(91_000) && link.needsClose(), "long freeze without callbacks");
        link.closed();
        for (int i = 0; i < 50; i++) {
            long now = 100_000L + 60_000L * i;
            link.failure(now);
            check(!link.ready(now + 100) && link.ready(now + 30_000), "bounded backoff");
        }
        link.success(4_000_000);
        link.failure(4_000_001);
        check(link.ready(4_002_001), "successful poll clears penalty");

        InboundReceipt inbound = new InboundReceipt();
        check(inbound.received("a") && !inbound.canPoll(), "SDK emits only once");
        long old = inbound.begin(1000);
        check(!inbound.due(2000), "do not duplicate a pending write");
        inbound.failed(old, 2100);
        check(inbound.due(4200) && inbound.ack() == null, "retry rejected write locally");
        long late = inbound.begin(4200);
        check(inbound.due(13_000), "callback timeout");
        long current = inbound.begin(13_000);
        check(!inbound.committed(late), "stale completion");
        check(inbound.committed(current) && "a".equals(inbound.ack()), "ack only after commit");
        inbound.reopened();
        check(inbound.canPoll() && inbound.ack() == null, "reload native receipt after close");
        check(!inbound.received("a") && "a".equals(inbound.ack()), "ack replay without write");
        inbound.acknowledged();
        check(inbound.canPoll() && inbound.ack() == null, "next item unblocked");
        inbound.received("b");
        long inFlight = inbound.begin(14_000);
        inbound.reopened();
        check(!inbound.committed(inFlight) && inbound.received("b"), "reopen before commit");
        System.out.println("SYNC_RECOVERY_PASS");
    }
}