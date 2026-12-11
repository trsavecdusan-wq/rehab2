package com.rehab2.calls

/** A timeout and a late prepared file may compete; only the current choice is delivered once. */
class CallSpeechDelivery {
    private var generation=0L
    private var delivered=false
    @Synchronized fun begin():Long { generation++;delivered=false;return generation }
    @Synchronized fun current(token:Long)=generation==token&&!delivered
    @Synchronized fun claim(token:Long):Boolean {
        if(!current(token))return false
        delivered=true;return true
    }
    @Synchronized fun cancel(){generation++;delivered=true}
}
