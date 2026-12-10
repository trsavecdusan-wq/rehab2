package com.rehab2.calls;

/** UI-thread handshake. Only the current, acknowledged lease may start native audio. */
public final class SpeechStartGate {
    public interface Driver { void prepare(long token); void release(long token); }
    public interface Reply { void ready(boolean allowed); }
    private final Driver driver;
    private long sequence, active;
    private Reply pending;
    public SpeechStartGate(Driver driver) { this.driver = driver; }
    public long begin(Reply reply) {
        long previous = active, token = ++sequence;
        Reply abandoned = pending;
        active = token; pending = reply;
        if (previous != 0) driver.release(previous);
        if (abandoned != null) abandoned.ready(false);
        if (active == token) driver.prepare(token); // Callback may have re-entered begin/cancel.
        return token;
    }
    public void acknowledge(long token, boolean allowed) {
        if (token != active || pending == null) return;
        Reply reply = pending; pending = null;
        if (!allowed) { active = 0; driver.release(token); }
        reply.ready(allowed);
    }
    public void cancel() {
        long token = active; Reply reply = pending;
        active = 0; pending = null;
        if (token != 0) driver.release(token);
        if (reply != null) reply.ready(false);
    }
    public boolean isPending(long token) { return active == token && pending != null; }
}
