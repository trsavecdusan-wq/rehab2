package com.rehab2.rehabilitation;

/** Shared offline lifecycle contract for E/F. A suggestion never starts therapy or produces speech. */
public final class ActivitySession {
    public enum State { SUGGESTED, WAITING, ACCEPTED, ACTIVE, PAUSED, DECLINED, STOPPED, COMPLETE }
    private final String patient,activity,language;
    private State state=State.SUGGESTED;
    private long generation=1;
    public ActivitySession(String patient,String activity,String language){
        this.patient=java.util.UUID.fromString(patient).toString();
        if(activity==null||activity.isEmpty()||language==null||language.isEmpty())throw new IllegalArgumentException();
        this.activity=activity;this.language=language;
    }
    public long generation(){return generation;}
    public static ActivitySession restorePaused(String patient,String activity,String language,long previousGeneration){
        if(previousGeneration<1||previousGeneration==Long.MAX_VALUE)throw new IllegalArgumentException();
        ActivitySession s=new ActivitySession(patient,activity,language);s.state=State.PAUSED;s.generation=previousGeneration+1;return s;
    }
    public State state(){return state;}
    public String patient(){return patient;}
    public String activity(){return activity;}
    public String language(){return language;}
    public boolean waitForChoice(String owner,long token){if(!valid(owner,token)||state!=State.SUGGESTED)return false;state=State.WAITING;generation++;return true;}
    public boolean accept(String owner,long token){if(!valid(owner,token)||(state!=State.SUGGESTED&&state!=State.WAITING))return false;state=State.ACCEPTED;generation++;return true;}
    public boolean start(String owner,long token){if(!valid(owner,token)||state!=State.ACCEPTED)return false;state=State.ACTIVE;generation++;return true;}
    public void decline(){if(state==State.SUGGESTED||state==State.WAITING){state=State.DECLINED;generation++;}}
    public void incomingCall(){if(state==State.ACTIVE){state=State.PAUSED;generation++;}}
    public boolean resumeByPatient(String owner){if(!patient.equals(owner)||state!=State.PAUSED)return false;state=State.ACTIVE;generation++;return true;}
    public void stop(){if(state!=State.STOPPED&&state!=State.COMPLETE&&state!=State.DECLINED){state=State.STOPPED;generation++;}}
    public boolean resultAllowed(String owner,long token){return valid(owner,token)&&state==State.ACTIVE;}
    public void complete(){if(state==State.ACTIVE){state=State.COMPLETE;generation++;}}
    private boolean valid(String owner,long token){return patient.equals(owner)&&token==generation;}
}
