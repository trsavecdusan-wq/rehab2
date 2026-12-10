package com.rehab2.rehabilitation;

import java.util.*;

/** Offline, explainable proposals. Never changes communication layout or starts an activity. */
public final class LearningPolicy {
    public static final class Sample {
        public final String patient, kind, language, outcome;
        public final int level, correct, incorrect, help, repeats;
        public Sample(String patient,String kind,String language,int level,int correct,int incorrect,int help,int repeats,String outcome){
            this.patient=patient;this.kind=kind;this.language=language;this.level=level;this.correct=correct;this.incorrect=incorrect;this.help=help;this.repeats=repeats;this.outcome=outcome;
        }
    }
    public static final class Proposal {
        public final int level; public final String reason;
        Proposal(int level,String reason){this.level=level;this.reason=reason;}
    }
    public static Proposal propose(String patient,String kind,String language,int current,int maximum,boolean manual,List<Sample> history){
        if(current<2||current>6||maximum<2||maximum>6)throw new IllegalArgumentException();
        int base=Math.min(current,maximum);
        if(manual)return new Proposal(base,"MANUAL_LEVEL");
        List<Sample> recent=new ArrayList<>();
        for(int i=history.size()-1;i>=0&&recent.size()<3;i--){Sample s=history.get(i);
            if(s.patient.equals(patient)&&s.kind.equals(kind)&&s.language.equals(language)&&s.level==base&&s.outcome.equals("COMPLETED"))recent.add(s);
        }
        if(recent.size()<3)return new Proposal(base,"NEED_THREE_COMPLETED");
        boolean independent=true;int difficult=0;
        for(Sample s:recent){if(s.correct<1||s.incorrect>0||s.help>0||s.repeats>0)independent=false;
            if(s.help>0||s.incorrect>=2||s.repeats>=2)difficult++;}
        if(independent&&base<maximum)return new Proposal(base+1,"THREE_INDEPENDENT_SUCCESSES");
        if(difficult>=2&&base>2)return new Proposal(base-1,"HELP_OR_RETRIES_IN_TWO_OF_THREE");
        return new Proposal(base,"KEEP_CURRENT");
    }
    /** Stable preference-first proposal, bounded by caregiver-approved available kinds. */
    public static List<String> plan(List<String> available,List<String> preferred,int limit){
        LinkedHashSet<String> result=new LinkedHashSet<>();
        for(String id:preferred)if(available.contains(id))result.add(id);
        result.addAll(available);
        List<String> out=new ArrayList<>(result);return new ArrayList<>(out.subList(0,Math.min(Math.max(0,limit),out.size())));
    }
    /** Priorities: caregiver goals, then categories with no completed practice, then least practiced.
     * Only the selected patient's current learning language is counted; refusal is not failure. */
    public static List<String> plan(String patient,String language,List<String> available,List<String> preferred,int limit,List<Sample> history){
        Map<String,Integer> counts=new HashMap<>();
        for(Sample s:history)if(s.patient.equals(patient)&&s.language.equals(language)&&s.outcome.equals("COMPLETED")) {
            String category=s.kind.split("_",2)[0];counts.put(category,counts.getOrDefault(category,0)+1);
        }
        List<String> ordered=new ArrayList<>(available);ordered.sort(Comparator.comparingInt(id->counts.getOrDefault(id,0)));
        return plan(ordered,preferred,limit);
    }
    public static boolean canSuggest(long now,long last,long deferredUntil,long interval){return interval>0&&now>=deferredUntil&&now>=last&&now-last>=interval;}
}
