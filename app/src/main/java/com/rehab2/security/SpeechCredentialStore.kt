package com.rehab2.security

import android.content.Context
import java.io.File
import org.json.JSONObject

/** Stable provider adapter; keeps existing key, ciphertext format and cache identity. */
internal class SpeechCredentialStore(context:Context) {
    private val store=EncryptedSettingsStore(context,"rehab-speech-provider-v1","speech-provider-v1",
        File(context.filesDir,"NovaRehab2/aac/config/speech_api.json"))
    fun read():JSONObject?=store.read()
    fun readSnapshot():JSONObject?=store.readSnapshot()
    fun save(value:JSONObject)=store.save(value)
    companion object {
        fun file(context:Context)=File(context.noBackupFilesDir,"security/speech-provider-v1.bin")
    }
}
