package com.rehab2.calls;

/** Transport-independent call lifecycle. Call IDs prevent late callbacks from reviving an ended call. */
public final class CallSession {
    public enum State { IDLE, RINGING_OUT, RINGING_IN, CONNECTING, CONNECTED, ENDED }
    private State state = State.IDLE;
    private String callId = "";
    private String peer = "";
    private long deadline;
    private long lastSelection = -1;
    public synchronized State state() { return state; }
    public synchronized boolean start(String id, String peerId, boolean incoming, boolean permitted, boolean paired, long now) {
        if (state != State.IDLE && state != State.ENDED) return false;
        if (!permitted || !paired || !valid(id) || !valid(peerId) || now < 0 || id.equals(callId)) return false;
        callId=id; peer=peerId; lastSelection=-1; deadline=now+45000;
        state=incoming?State.RINGING_IN:State.RINGING_OUT; return true;
    }
    public synchronized boolean answer(String id, long now) {
        expire(now);
        if (!callId.equals(id) || (state!=State.RINGING_IN && state!=State.RINGING_OUT)) return false;
        state=State.CONNECTING; deadline=now+30000; return true;
    }
    public synchronized boolean connected(String id, long now) {
        expire(now);
        if (!callId.equals(id) || state!=State.CONNECTING) return false;
        state=State.CONNECTED; return true;
    }
    public synchronized boolean end(String id) {
        if (!callId.equals(id) || state==State.IDLE || state==State.ENDED) return false;
        state=State.ENDED; return true;
    }
    public synchronized void expire(long now) {
        if ((state==State.RINGING_IN || state==State.RINGING_OUT || state==State.CONNECTING) && now>=deadline) state=State.ENDED;
    }
    public synchronized void permissionsChanged(boolean permitted, boolean paired) {
        if ((!permitted || !paired) && state!=State.IDLE) state=State.ENDED;
    }
    /** Ordered reliable channel only. Do not speak a duplicated or stale AAC selection. */
    public synchronized boolean receiveSelection(String id, String sender, long sequence) {
        if(state!=State.CONNECTED || !callId.equals(id) || !peer.equals(sender) || sequence<0 || sequence<=lastSelection) return false;
        lastSelection=sequence; return true;
    }
    private static boolean valid(String value) { return value!=null && value.matches("[A-Za-z0-9_-]{1,128}"); }
}
