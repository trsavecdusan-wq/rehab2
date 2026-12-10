package com.rehab2.calls

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import org.json.JSONObject

/** Communication routing only; never alters stream volume or the user's microphone mute. */
@Suppress("DEPRECATION")
object CallAudioSession {
    private val leases=mutableSetOf<Any>()
    private var previousMode=AudioManager.MODE_NORMAL
    private var previousSpeaker=false
    private var previousDevice:AudioDeviceInfo?=null
    private var selectedDeviceId:Int?=null
    @Synchronized fun acquire(c:Context,lease:Any){
        if(!leases.add(lease)||leases.size>1)return
        val audio=c.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        previousMode=audio.mode;previousSpeaker=audio.isSpeakerphoneOn
        previousDevice=if(Build.VERSION.SDK_INT>=31)audio.communicationDevice else null
        selectedDeviceId=null
        runCatching {
            if(previousMode==AudioManager.MODE_NORMAL || previousMode==AudioManager.MODE_IN_COMMUNICATION){
                audio.mode=AudioManager.MODE_IN_COMMUNICATION
                val external=if(Build.VERSION.SDK_INT>=23)audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any {
                    it.type in setOf(AudioDeviceInfo.TYPE_WIRED_HEADSET,AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                        AudioDeviceInfo.TYPE_BLUETOOTH_SCO,AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,AudioDeviceInfo.TYPE_USB_HEADSET,
                        AudioDeviceInfo.TYPE_USB_DEVICE,AudioDeviceInfo.TYPE_BLE_HEADSET)
                }else audio.isWiredHeadsetOn||audio.isBluetoothScoOn
                if(!external){
                    if(Build.VERSION.SDK_INT>=31){
                        audio.availableCommunicationDevices.firstOrNull{it.type==AudioDeviceInfo.TYPE_BUILTIN_SPEAKER}?.let {
                            if(audio.setCommunicationDevice(it))selectedDeviceId=it.id
                        }
                    }else audio.isSpeakerphoneOn=true
                }
            }
        }.onFailure {CallDiagnostics.event(c,"AUDIO_ROUTE_FAILED")}
        CallDiagnostics.event(c,"AUDIO_ROUTE",JSONObject().put("code",audio.mode).put("audio",!audio.isMicrophoneMute).put("local",audio.isSpeakerphoneOn))
    }
    @Synchronized fun release(c:Context,lease:Any){
        if(!leases.remove(lease)||leases.isNotEmpty())return
        val audio=c.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        runCatching {
            if(Build.VERSION.SDK_INT>=31){
                if(selectedDeviceId!=null&&audio.communicationDevice?.id==selectedDeviceId){
                    val old=previousDevice
                    if(old!=null&&audio.availableCommunicationDevices.any{it.id==old.id})audio.setCommunicationDevice(old)
                    else audio.clearCommunicationDevice()
                }
            }else if(audio.isSpeakerphoneOn)audio.isSpeakerphoneOn=previousSpeaker
            if(audio.mode==AudioManager.MODE_IN_COMMUNICATION)audio.mode=previousMode
        }.onFailure {CallDiagnostics.event(c,"AUDIO_ROUTE_RESTORE_FAILED")}
        previousDevice=null;selectedDeviceId=null
    }
}
