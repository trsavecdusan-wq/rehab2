package com.rehab2.audiolevelprobe;

import android.app.Instrumentation;
import android.content.Context;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.os.Bundle;
import org.json.JSONArray;
import org.json.JSONObject;

/** Test-only, read-only public API probe. No recording, permission changes or patient data. */
public final class AudioLevelProbe extends Instrumentation {
    @Override public void onCreate(Bundle args) { super.onCreate(args); start(); }
    @Override public void onStart() {
        Bundle result=new Bundle();
        try {
            AudioManager audio=(AudioManager)getContext().getSystemService(Context.AUDIO_SERVICE);
            int max=audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            JSONArray levels=new JSONArray();
            for(int index=Math.max(1,max-4);index<=max;index++) {
                float db=audio.getStreamVolumeDb(AudioManager.STREAM_MUSIC,index,AudioDeviceInfo.TYPE_BUILTIN_SPEAKER);
                levels.put(new JSONObject().put("index",index).put("db",db));
            }
            result.putString("levels",levels.toString());finish(-1,result);
        } catch(Exception error) { result.putString("error",error.getClass().getSimpleName());finish(1,result); }
    }
}
