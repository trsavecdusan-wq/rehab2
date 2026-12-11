package com.rehab2.settings

/** Uses the existing encrypted database and settings transaction, never a second settings copy. */
class SettingsReviewStore(private val store:SettingsStore) {
    data class Loaded(val progress:SettingsReview,val reset:Boolean)
    private fun ids()=SettingsCatalog.all.map{it.id}
    private fun id(reviewer:String):String{require(SettingsReview.validReviewer(reviewer));return "settings_review_$reviewer"}
    fun load(owner:String,reviewer:String):Loaded=store.db.atomic {
        val snapshot=store.read(owner);val record=store.db.list(owner,"state").firstOrNull{it.id==id(reviewer)}
        if(record==null)return@atomic Loaded(SettingsReview.fresh(owner,reviewer,SettingsCatalog.VERSION,snapshot.revision),false)
        val raw=record.value
        // Never attribute another reviewer/patient's work to the selected one.
        check(raw.getString("owner")==owner&&raw.getString("reviewer")==reviewer){"REVIEW_OWNER_MISMATCH"}
        if(raw.getString("catalog")!=SettingsCatalog.VERSION||raw.getLong("revision")!=snapshot.revision)
            return@atomic Loaded(SettingsReview.fresh(owner,reviewer,SettingsCatalog.VERSION,snapshot.revision,record.revision),true)
        val value=SettingsReview.read(raw,owner,reviewer,ids());check(value.sequence==record.revision){"REVIEW_CONFLICT"}
        Loaded(value,false)
    }
    private fun validate(p:SettingsReview){
        check(p.catalog==SettingsCatalog.VERSION&&store.read(p.owner).revision==p.revision){"REVISION_CONFLICT"}
        val record=store.db.list(p.owner,"state").firstOrNull{it.id==id(p.reviewer)}
        check((record?.revision?:0)==p.sequence){"REVIEW_CONFLICT"}
    }
    private fun write(p:SettingsReview):SettingsReview {
        require(p.sequence<Long.MAX_VALUE&&p.transactions.size<=1000)
        val next=p.copy(sequence=p.sequence+1)
        SettingsReview.read(next.json(),next.owner,next.reviewer,ids())
        store.db.put(p.owner,"state",id(p.reviewer),p.sequence,next.json());return next
    }
    fun checkpoint(p:SettingsReview,index:Int,stopped:Boolean):SettingsReview=store.db.atomic {
        validate(p);require(index in ids().indices);write(p.copy(index=index,stopped=stopped))
    }
    fun advance(p:SettingsReview,skip:Boolean,values:Map<String,String>,reason:String):SettingsReview=store.db.atomic {
        validate(p);require(!p.stopped&&(!skip||values.isEmpty()))
        val ids=ids();require(values.keys.all{it==ids[p.index]})
        // Settings, audit and review cursor are committed together, even across process death.
        val transaction=if(values.isEmpty())"" else store.save(p.owner,p.revision,values,"guide","local_pin",reason)
        write(p.mark(ids,skip,store.read(p.owner).revision,transaction))
    }
}
