package com.rehab2.camera

import android.app.Activity
import com.rehab2.aac.AacPatientImages
import com.rehab2.SettingsCenterActivity

/** Called only after the existing administrator PIN; edits use the shared catalog. */
object MirrorSettings {
    fun show(a:Activity) = SettingsCenterActivity.openCategoryAfterPin(a,AacPatientImages.store(a).currentPatientId(),"mirror")
}
