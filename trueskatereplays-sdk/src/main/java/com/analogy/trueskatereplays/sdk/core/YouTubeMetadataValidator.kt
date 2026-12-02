package com.analogy.trueskatereplays.sdk.core

data class ValidationResult(val valid: Boolean, val reasons: List<String> = emptyList()) {
    companion object {
        val OK = ValidationResult(true)
        fun invalid(reasons: List<String>) = ValidationResult(false, reasons)
    }
}

object YouTubeMetadataValidator {
    const val REQUIRED_CATEGORY_ID = "20"
    const val MAX_DURATION_SECONDS = 180
    const val REQUIRED_HASHTAG = "#True Skate ReplaysReplay"

    fun validate(categoryId: String, durationSeconds: Int, tags: List<String> = emptyList()): ValidationResult {
        val reasons = mutableListOf<String>()
        if (categoryId != REQUIRED_CATEGORY_ID) {
            reasons.add("Gaming categoryId 20 is required; received $categoryId")
        }
        if (durationSeconds <= 0 || durationSeconds > MAX_DURATION_SECONDS) {
            reasons.add("Clip duration must be between 1 and $MAX_DURATION_SECONDS seconds; received $durationSeconds")
        }
        if (tags.none { it.equals(REQUIRED_HASHTAG, ignoreCase = true) }) {
            reasons.add("Clip must be tagged $REQUIRED_HASHTAG")
        }
        return if (reasons.isEmpty()) ValidationResult.OK else ValidationResult.invalid(reasons)
    }

    fun validate(request: ClipPublishRequest): ValidationResult =
        validate(request.categoryId, request.durationSeconds, request.tags)
}
