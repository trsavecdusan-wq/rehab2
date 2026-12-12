package com.rehab2.aac

/** Fill legacy omissions without dropping personal provenance, audio or semantic metadata. */
object AacCatalogMerge {
    fun merge(fallback: AacItem, stored: AacItem, legacyPlacements: List<AacPlacement>): AacItem {
        require(fallback.id == stored.id)
        if (stored.locked || stored.userEdited || stored.translationManualOverride) {
            // Empty links/placements may be an intentional edit; do not resurrect defaults.
            return stored.copy(fixedTopRowPosition = AacFixedTopRow.positions[stored.id])
        }
        // Start with the saved object: future fields must not silently disappear in this overlay.
        return stored.copy(
            audioSl = stored.audioSl.ifBlank { fallback.audioSl },
            labelSl = stored.labelSl.ifBlank { fallback.labelSl },
            speakTextSl = stored.speakTextSl ?: fallback.speakTextSl,
            labelUk = stored.labelUk ?: fallback.labelUk,
            labelEn = stored.labelEn ?: fallback.labelEn,
            speakTextUk = stored.speakTextUk ?: fallback.speakTextUk,
            speechText = stored.speechText ?: fallback.speechText,
            speechTextEn = stored.speechTextEn ?: fallback.speechTextEn,
            labelByLanguage = stored.labelByLanguage.ifEmpty { fallback.labelByLanguage },
            speechTextByLanguage = stored.speechTextByLanguage.ifEmpty { fallback.speechTextByLanguage },
            activeLanguages = stored.activeLanguages.ifEmpty { fallback.activeLanguages },
            questionByLanguage = stored.questionByLanguage.ifEmpty { fallback.questionByLanguage },
            imagePath = stored.imagePath.ifBlank { fallback.imagePath },
            iconSource = if (stored.imagePath.isNotBlank()) stored.iconSource else fallback.iconSource,
            categoryId = stored.categoryId ?: fallback.categoryId,
            scenarioIds = stored.scenarioIds.ifEmpty { fallback.scenarioIds },
            conceptId = stored.conceptId ?: fallback.conceptId,
            meaning = stored.meaning ?: fallback.meaning,
            meaningId = stored.meaningId ?: fallback.meaningId,
            meaningType = stored.meaningType ?: fallback.meaningType,
            meaningGroup = stored.meaningGroup ?: fallback.meaningGroup,
            semanticTags = stored.semanticTags.ifEmpty { fallback.semanticTags },
            searchKeywordsByLanguage = stored.searchKeywordsByLanguage.ifEmpty { fallback.searchKeywordsByLanguage },
            translationCacheMeta = stored.translationCacheMeta.ifEmpty { fallback.translationCacheMeta },
            learningRepresentations = stored.learningRepresentations.ifEmpty { fallback.learningRepresentations },
            sentenceRole = stored.sentenceRole ?: fallback.sentenceRole,
            questionSl = stored.questionSl ?: fallback.questionSl,
            questionUk = stored.questionUk ?: fallback.questionUk,
            followUpQuestion = stored.followUpQuestion ?: fallback.followUpQuestion,
            parentId = stored.parentId ?: fallback.parentId,
            suggestedIconPath = stored.suggestedIconPath ?: fallback.suggestedIconPath,
            children = stored.children.ifEmpty { fallback.children },
            visibleUnderIds = stored.visibleUnderIds.ifEmpty { fallback.visibleUnderIds },
            placements = legacyPlacements,
            fixedTopRowPosition = AacFixedTopRow.positions[stored.id]
        )
    }
}
