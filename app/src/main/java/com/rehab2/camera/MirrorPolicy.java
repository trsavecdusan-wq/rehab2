package com.rehab2.camera;

/** Independent clocks; stale timer callbacks cannot switch or close a newer mirror session. */
public final class MirrorPolicy {
    private long generation;
    private boolean open, front=true;
    public long open() { open=true; front=true; return ++generation; }
    public long close() { open=false; return ++generation; }
    public long switchLens() { if (open) { front=!front; ++generation; } return generation; }
    public boolean current(long token) { return open && token==generation; }
    public boolean returnToFront(long token) { if (!current(token) || front) return false; front=true; ++generation; return true; }
    public boolean isFront() { return front; }
    public long generation() { return generation; }
    public static boolean validDelay(int seconds) { return seconds==0 || seconds==10 || seconds==15 || seconds==30 || seconds==60 || seconds==120 || seconds==300; }
}
