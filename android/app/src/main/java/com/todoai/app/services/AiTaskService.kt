package com.todoai.app.services

import com.google.firebase.functions.FirebaseFunctions
import com.todoai.app.model.AiTaskSuggestion
import com.todoai.app.model.AvailabilityWindow
import com.todoai.app.model.GeoPoint
import com.todoai.app.model.TaskRecommendation
import com.todoai.app.model.TodoTask
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.tasks.await

interface AiTaskService {
    suspend fun suggestTaskDetails(taskText: String, userContext: Map<String, String>): AiTaskSuggestion
    suspend fun rankTasksForFreeTime(
        window: AvailabilityWindow,
        tasks: List<TodoTask>,
        currentLocation: GeoPoint?
    ): List<TaskRecommendation>
}

class LocalAiTaskService : AiTaskService {
    override suspend fun suggestTaskDetails(taskText: String, userContext: Map<String, String>): AiTaskSuggestion {
        val normalized = taskText.trim().replace(Regex("\\s+"), " ")
        require(normalized.isNotBlank()) { "taskText is required" }

        val lower = normalized.lowercase()
        val start = inferStart(lower)

        return AiTaskSuggestion(
            title = normalized.take(70),
            notes = normalized,
            scheduledStart = start,
            scheduledEnd = start?.plus(Duration.ofHours(1)),
            placeId = null,
            coordinates = null,
            aiReason = "Suggested from task wording, urgency, and available location context.",
            aiConfidence = 0.62
        )
    }

    override suspend fun rankTasksForFreeTime(
        window: AvailabilityWindow,
        tasks: List<TodoTask>,
        currentLocation: GeoPoint?
    ): List<TaskRecommendation> =
        tasks
            .filter { it.status == com.todoai.app.model.TaskStatus.OPEN }
            .mapNotNull { task ->
                val fitsDate = task.scheduledStart?.let { it >= window.start && it <= window.end } ?: true
                if (!fitsDate) return@mapNotNull null

                TaskRecommendation(
                    taskId = task.id,
                    title = task.title,
                    scheduledStart = task.scheduledStart,
                    scheduledEnd = task.scheduledEnd,
                    coordinates = task.coordinates,
                    score = if (fitsDate) 1 else 0,
                    reason = "Recommended because it fits the selected time window."
                )
            }
            .sortedByDescending { it.score }

    private fun inferStart(lower: String): Instant? {
        val zone = ZoneId.systemDefault()
        val date = if ("tomorrow" in lower) LocalDate.now(zone).plusDays(1) else LocalDate.now(zone)
        val time = when {
            "morning" in lower -> LocalTime.of(9, 0)
            "evening" in lower -> LocalTime.of(18, 0)
            else -> LocalTime.now(zone).plusHours(1).withMinute(0).withSecond(0).withNano(0)
        }
        return date.atTime(time).atZone(zone).toInstant()
    }

}

class FirebaseAiTaskService(
    private val functions: FirebaseFunctions = FirebaseFunctions.getInstance()
) : AiTaskService {
    override suspend fun suggestTaskDetails(taskText: String, userContext: Map<String, String>): AiTaskSuggestion {
        val data = mapOf("taskText" to taskText, "userContext" to userContext)
        val result = functions.getHttpsCallable("suggestTaskDetails").call(data).await().getData()
        return (result as Map<*, *>).toSuggestion()
    }

    override suspend fun rankTasksForFreeTime(
        window: AvailabilityWindow,
        tasks: List<TodoTask>,
        currentLocation: GeoPoint?
    ): List<TaskRecommendation> {
        val data = mapOf(
            "window" to window.toPayload(),
            "currentLocation" to currentLocation?.toPayload()
        )
        val result = functions.getHttpsCallable("rankTasksForFreeTime").call(data).await().getData() as Map<*, *>
        val recommendations = result["recommendations"] as? List<*> ?: emptyList<Any>()
        return recommendations.mapNotNull { (it as? Map<*, *>)?.toRecommendation() }
    }

    private fun Map<*, *>.toSuggestion(): AiTaskSuggestion =
        AiTaskSuggestion(
            title = this["title"] as? String ?: "",
            notes = this["notes"] as? String ?: "",
            scheduledStart = (this["scheduledStart"] as? String)?.let(Instant::parse),
            scheduledEnd = (this["scheduledEnd"] as? String)?.let(Instant::parse),
            placeId = this["placeId"] as? String,
            coordinates = (this["coordinates"] as? Map<*, *>)?.toGeoPoint(),
            aiReason = this["aiReason"] as? String ?: "",
            aiConfidence = (this["aiConfidence"] as? Number)?.toDouble() ?: 0.0
        )

    private fun Map<*, *>.toRecommendation(): TaskRecommendation =
        TaskRecommendation(
            taskId = this["taskId"] as? String ?: "",
            title = this["title"] as? String ?: "",
            scheduledStart = (this["scheduledStart"] as? String)?.let(Instant::parse),
            scheduledEnd = (this["scheduledEnd"] as? String)?.let(Instant::parse),
            coordinates = (this["coordinates"] as? Map<*, *>)?.toGeoPoint(),
            score = (this["score"] as? Number)?.toInt() ?: 0,
            reason = this["reason"] as? String ?: ""
        )

    private fun Map<*, *>.toGeoPoint(): GeoPoint =
        GeoPoint(
            latitude = (this["latitude"] as? Number)?.toDouble() ?: 0.0,
            longitude = (this["longitude"] as? Number)?.toDouble() ?: 0.0
        )

    private fun AvailabilityWindow.toPayload(): Map<String, Any> =
        mapOf(
            "source" to source.name.lowercase(),
            "start" to start.toString(),
            "end" to end.toString(),
            "locationContext" to locationContext
        )

    private fun GeoPoint.toPayload(): Map<String, Double> =
        mapOf("latitude" to latitude, "longitude" to longitude)
}
