package com.rehab2.radio

/** Text only: never changes a station, its stream or its persisted custom label. */
object RadioStationLabels {
    fun normalize(raw: String): String = raw.replace("\r", "")
        .split("\n").map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n")

    fun derive(name: String): String = name.trim().replace(Regex("\\s+"), " ")

    fun display(name: String, savedLabel: String): String {
        val fullName = derive(name)
        val label = normalize(savedLabel)
        if (label.isBlank()) return fullName
        // Old automatically derived labels lost everything after 12 chars on each
        // of two lines. Recover only an exact old derivation, for display only.
        // Other custom labels remain authoritative; there is no file migration.
        if (fullName.isNotBlank()) {
            val words = fullName.split(" ")
            val legacy = normalize(if (words.size == 1) words.first().take(12)
                else words.first().take(12) + "\n" + words.drop(1).joinToString(" ").take(12))
            if (label == legacy) return fullName
        }
        return label
    }
}
