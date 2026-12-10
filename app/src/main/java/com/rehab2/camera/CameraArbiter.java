package com.rehab2.camera;

import java.util.ArrayList;

/** Serialized actor. A new owner never starts before the former owner acknowledges release. */
public final class CameraArbiter {
    public interface Client { void granted(long generation); void revoked(long generation, Runnable released); }
    public final class Ticket {
        private final int priority;
        private final Client client;
        private boolean cancelled;
        private long generation;
        private Ticket(int p, Client c) { priority=p; client=c; }
        public void cancel() { cancelled=true; reconcile(); }
        public boolean active(long token) { return current==this && !releasing && !cancelled && generation==token; }
    }
    private final ArrayList<Ticket> requests=new ArrayList<>();
    private Ticket current;
    private boolean releasing;
    private long serial;
    public Ticket request(int priority, Client client) {
        Ticket ticket=new Ticket(priority,client); requests.add(ticket); return ticket;
    }
    /** Called after the caller has stored its Ticket, so synchronous callbacks can use it. */
    public void reconcile() {
        for (java.util.Iterator<Ticket> i=requests.iterator(); i.hasNext();) { Ticket t=i.next(); if(t.cancelled && t!=current)i.remove(); }
        if (releasing) return;
        Ticket next=null;
        for (Ticket t:requests) if (!t.cancelled && (next==null || t.priority>next.priority)) next=t;
        if (current==next) return;
        if (current!=null) {
            Ticket old=current; long token=old.generation; releasing=true;
            old.client.revoked(token, () -> {
                if (current!=old || !releasing || old.generation!=token) return;
                current=null; releasing=false; reconcile();
            });
        } else if (next!=null) {
            current=next; next.generation=++serial; next.client.granted(next.generation);
        }
    }
}
