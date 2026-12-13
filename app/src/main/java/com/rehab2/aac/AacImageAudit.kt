package com.rehab2.aac

import android.content.Context
import android.graphics.BitmapFactory
import java.io.File

/** Local diagnostic only: no image bytes, personal paths or text are logged/exported. Run off UI. */
object AacImageAudit {
    enum class Issue { PERSONAL_SOURCE_UNAVAILABLE, SOURCE_UNAVAILABLE, IMAGE_UNREADABLE }
    fun inspect(context: Context, item: AacItem): Set<Issue> = buildSet {
        val personal = runCatching {
            val store = AacPatientImages.store(context)
            val patient = store.currentPatientId()
            if (store.hasBinding(patient, item.id)) {
                val original = store.resolve(patient, item.id)
                if (original?.isFile != true) add(Issue.PERSONAL_SOURCE_UNAVAILABLE)
                else if (!readable(original)) add(Issue.IMAGE_UNREADABLE)
                true
            } else false
        }.getOrElse { add(Issue.PERSONAL_SOURCE_UNAVAILABLE); false }
        if (!personal && item.imagePath.isNotBlank() && item.iconSource != IconSource.SYSTEM &&
            AacStoragePaths.resolveIconFile(context, item.imagePath, item.iconSource)?.isFile != true)
            add(Issue.SOURCE_UNAVAILABLE)
        val selected = AacPatientImages.resolve(context, item)
        // An intentional text-only record is not a missing file. A missing personal
        // binding above still reports its error even when the text fallback works.
        if (selected == null || !selected.isFile) {
            if (personal || item.imagePath.isNotBlank()) add(Issue.SOURCE_UNAVAILABLE)
        }
        else if (!readable(selected)) add(Issue.IMAGE_UNREADABLE)
    }

    fun readable(file: File): Boolean = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false
        var sample = 1
        while (bounds.outWidth / sample > 128 || bounds.outHeight / sample > 128) sample *= 2
        val bitmap = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return false
        bitmap.recycle()
        true
    }.getOrDefault(false)
}
