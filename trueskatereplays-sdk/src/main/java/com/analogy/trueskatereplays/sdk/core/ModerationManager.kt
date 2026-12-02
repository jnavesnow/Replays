package com.analogy.trueskatereplays.sdk.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class ModerationDecision(val hidden: Boolean, val flagCount: Int)

data class ModerationSnapshot(
    val acceptedTermsVersion: Int? = null,
    val blockedCreatorIds: Set<String> = emptySet(),
    val flagCounts: Map<String, Int> = emptyMap(),
    val flagReporters: Map<String, Set<String>> = emptyMap(),
    val hiddenClipIds: Set<String> = emptySet(),
)

class ModerationManager(private val flagThreshold: Int = 3) {
    companion object {
        const val CURRENT_TERMS_VERSION = 1
    }

    private val _snapshot = MutableStateFlow(ModerationSnapshot())
    val snapshot: StateFlow<ModerationSnapshot> = _snapshot.asStateFlow()

    fun hasAcceptedTerms(): Boolean = _snapshot.value.acceptedTermsVersion == CURRENT_TERMS_VERSION

    fun acceptTerms() {
        _snapshot.update { it.copy(acceptedTermsVersion = CURRENT_TERMS_VERSION) }
    }

    fun blockCreator(creatorId: String) {
        if (creatorId.isBlank()) return
        _snapshot.update { it.copy(blockedCreatorIds = it.blockedCreatorIds + creatorId) }
    }

    fun unblockCreator(creatorId: String) {
        _snapshot.update { it.copy(blockedCreatorIds = it.blockedCreatorIds - creatorId) }
    }

    fun isCreatorBlocked(creatorId: String): Boolean = creatorId in _snapshot.value.blockedCreatorIds

    fun flagClip(clipId: String, reporterId: String): ModerationDecision {
        var result = ModerationDecision(false, 0)
        _snapshot.update { current ->
            val reporters = current.flagReporters[clipId].orEmpty()
            if (reporterId in reporters) {
                result = ModerationDecision(clipId in current.hiddenClipIds, current.flagCounts[clipId].orEmptyCount())
                current
            } else {
                val count = current.flagCounts[clipId].orEmptyCount() + 1
                val hidden = count >= flagThreshold
                result = ModerationDecision(hidden, count)
                current.copy(
                    flagCounts = current.flagCounts + (clipId to count),
                    flagReporters = current.flagReporters + (clipId to (reporters + reporterId)),
                    hiddenClipIds = if (hidden) current.hiddenClipIds + clipId else current.hiddenClipIds,
                )
            }
        }
        return result
    }

    fun isVisible(clip: ClipItem): Boolean {
        val state = _snapshot.value
        return !clip.hidden &&
            clip.creatorId !in state.blockedCreatorIds &&
            clip.id !in state.hiddenClipIds
    }

    private fun Int?.orEmptyCount(): Int = this ?: 0
}
