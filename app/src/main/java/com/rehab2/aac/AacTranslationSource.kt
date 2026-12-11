package com.rehab2.aac

import java.security.MessageDigest
import java.util.Locale

/** Reads originals, never presentation fallbacks, corrected speech or another language. */
data class AacTranslationSource(val language:String,val label:String,val speech:String,val question:String) {
    val text:String get()="label=$label\nspeech=$speech\nquestion=$question"
    // Length framing keeps whitespace, newlines and field boundaries unambiguous.
    val fingerprint:String get()=hash(listOf(language,label,speech,question).joinToString(""){"${it.length}:$it"})
    fun matches(entry:AacTranslationCacheEntry?,target:String):Boolean {
        if(entry==null || AacLanguageResolver.normalize(entry.sourceLanguage)!=language ||
            AacLanguageResolver.normalize(entry.targetLanguage)!=AacLanguageResolver.normalize(target))return false
        if(entry.sourceTextHash==fingerprint)return true
        // Existing valid SL caches remain valid. Old non-SL metadata described SL text incorrectly.
        return language=="sl" && normalizeLegacy(entry.sourceText)==normalizeLegacy(text) &&
            entry.sourceTextHash==hash(normalizeLegacy(text))
    }
    companion object {
        private val whitespace=Regex("\\s+")
        private fun normalizeLegacy(text:String)=text.trim().replace(whitespace," ")
        private fun hash(text:String)=MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
            .joinToString(""){String.format(Locale.ROOT,"%02x",it)}
        fun mayReplace(item:AacItem,target:String):Boolean {
            if(item.locked || item.userEdited || item.translationManualOverride)return false
            val source=from(item)?:return false
            val entry=item.translationCacheMeta[AacLanguageResolver.normalize(target)]?:return false
            return source.language!=AacLanguageResolver.normalize(target) && !source.matches(entry,target)
        }
        fun from(item:AacItem):AacTranslationSource? {
            val language=AacLanguageResolver.normalize(item.baseLanguage)
            val label=(item.labelByLanguage[language]?:when(language){"sl"->item.labelSl;"uk"->item.labelUk;"en"->item.labelEn;else->null}).orEmpty().trim()
            if(label.isBlank())return null // An identifier is not source text.
            val speech=(item.speechTextByLanguage[language]?:when(language){"sl"->item.speakTextSl;"uk"->item.speakTextUk;"en"->item.speechTextEn;else->null}
                ?:item.speechText).orEmpty().trim().ifBlank{label}
            val question=(item.questionByLanguage[language]?:when(language){"sl"->item.questionSl;"uk"->item.questionUk;else->null}).orEmpty().trim()
            return AacTranslationSource(language,label,speech,question)
        }
    }
}
