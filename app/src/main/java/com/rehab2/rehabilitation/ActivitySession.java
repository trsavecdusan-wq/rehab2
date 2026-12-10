package com.rehab2.rehabilitation;

/** Shared offline lifecycle contract for E/F. A suggestion never starts therapy or produces speech. */
public final class ActivitySession {
    public enum State { SUGGESTED, ACTIVE, PAUSED, DECLINED, STOPPED, COMPLETE }
    private final String patient,activity,language;
    private State state=State.SUGGESTED;
    private long generation=1;
    public ActivitySession(String patient,String activity,String language){
        this.patient=java.util.UUID.fromString(patient).toString();
        if(activity==null||activity.isEmpty()||language==null||language.isEmpty())throw new IllegalArgumentException();
        this.activity=activity;this.language=language;
    }
    public long generation(){return generation;}
    public State state(){return state;}
    public boolean accept(String owner,long token){if(!valid(owner,token)||state!=State.SUGGESTED)return false;state=State.ACTIVE;generation++;return true;}
    public void decline(){if(state==State.SUGGESTED){state=State.DECLINED;generation++;}}
    public void incomingCall(){if(state==State.ACTIVE){state=State.PAUSED;generation++;}}
    public boolean resumeByPatient(String owner){if(!patient.equals(owner)||state!=State.PAUSED)return false;state=State.ACTIVE;generation++;return true;}
    public void stop(){state=State.STOPPED;generation++;}
    public boolean resultAllowed(String owner,long token){return valid(owner,token)&&state==State.ACTIVE;}
    public void complete(){if(state==State.ACTIVE){state=State.COMPLETE;generation++;}}
    private boolean valid(String owner,long token){return patient.equals(owner)&&token==generation;}
}
