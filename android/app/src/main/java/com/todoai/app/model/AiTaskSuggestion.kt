package com.todoai.app.model

import java.time.Instant

data class AiTaskSuggestion(
    val title: String,
    val notes: String,
    val scheduledStart: Instant?,
    val scheduledEnd: Instant?,
    val placeId: String?,
    val coordinates: GeoPoint?,
    val aiReason: String,
    val aiConfidence: Double
) {
    fun toTask(userId: String = "local-user"): TodoTask =
        TodoTask(
            userId = userId,
            title = title,
            notes = notes,
            scheduledStart = scheduledStart,
            scheduledEnd = scheduledEnd,
            placeId = placeId,
            coordinates = coordinates,
            aiReason = aiReason,
            aiConfidence = aiConfidence
        )
}

data class TaskRecommendation(
    val taskId: String,
    val title: String,
    val scheduledStart: Instant?,
    val scheduledEnd: Instant?,
    val coordinates: GeoPoint?,
    val score: Int,
    val reason: String
)

