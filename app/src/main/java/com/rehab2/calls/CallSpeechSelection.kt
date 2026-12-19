package com.rehab2.calls

import com.rehab2.aac.AacItem
import com.rehab2.aac.AacLanguageResolver
import com.rehab2.aac.AacLocalizedTextResolver
import com.rehab2.aac.AacPatientVoiceSettings
import com.rehab2.aac.AacTranslationSource
import com.rehab2.settings.L10n
import java.security.MessageDigest

/** An immutable utterance chosen by the patient. Remote IDs never resolve to local vocabulary. */
data class CallSpeechSelection private constructor(
    val sourceLanguage:String,
    val original:String,
    val semantic:String,
    val catalogRevision:String,
    val variants:Map<String,String>
) {
    data class Choice(val text:String,val language:String,val originalFallback:Boolean)
    fun choose(language:String):Choice = variants[language]?.let{Choice(it,language,false)}
        ?:Choice(original,sourceLanguage,language!=sourceLanguage)

    companion object {
        private fun hash(value:String)=MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
            .joinToString(""){"%02x".format(it)}
        fun create(text:String,language:String,item:AacItem?):CallSpeechSelection {
            val source=AacLanguageResolver.normalize(language)
            require(source in L10n.supported()&&text.isNotBlank()&&text.length<=2000)
            val original=text.trim()
            val variants=linkedMapOf(source to original)
            var semantic="original"
            if(item!=null){
                val phraseKey="content.answer.${item.id}"
                val isAnswer=item.id in setOf("yes","no","not_this","water","tea","coffee","juice","bread","soup","outside","home","room","shop") &&
                    L10n.contains(phraseKey,source) && L10n.text(phraseKey,source)==original
                val key=if(isAnswer)phraseKey else "content.starter.${item.id}.speech"
                // Exact shipped text AND provenance are required. An equal icon ID is never enough.
                val factory=!item.userEdited&&!item.locked&&!item.translationManualOverride&&!item.meaningId.isNullOrBlank()&&
                    L10n.contains(key,source)&&runCatching{AacPatientVoiceSettings.itemText(item,L10n.text(key,source),source)==original}.getOrDefault(false)
                if(factory){
                    semantic=key
                    for(target in L10n.supported())if(target!=source&&L10n.contains(key,target)){
                        runCatching{AacPatientVoiceSettings.itemText(item,L10n.text(key,target),target)}.getOrNull()
                            ?.takeIf{it.isNotBlank()&&it.length<=2000}?.let{variants[target]=it}
                    }
                }else {
                    val stored=AacTranslationSource.from(item)
                    // Personal/generated content uses only translations tied to this exact original.
                    // Unstamped manual/legacy alternatives remain untouched but are not guessed valid.
                    if(stored!=null&&stored.language==source&&stored.speech==original){
                        for(target in L10n.supported())if(target!=source&&stored.matches(item.translationCacheMeta[target],target)){
                            val resolved=AacLocalizedTextResolver.resolveSpeakTextResult(item,target)
                            if(!resolved.usedLanguageFallback&&resolved.languageCode==target&&resolved.text.isNotBlank()&&resolved.text.length<=2000)
                                variants[target]=resolved.text
                        }
                        if(variants.size>1)semantic="personal:"+stored.fingerprint
                    }
                }
            }
            // Version covers the actual meaning/text snapshot, including language and grammar.
            val canonical=listOf("call-speech-v2",semantic,source)+variants.toSortedMap().flatMap{listOf(it.key,it.value)}
            return CallSpeechSelection(source,original,semantic,hash(canonical.joinToString(""){"${it.length}:$it"}),variants.toMap())
        }
    }
}
