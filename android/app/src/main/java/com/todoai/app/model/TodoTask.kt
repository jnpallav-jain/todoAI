package com.todoai.app.model

import java.time.Instant
import java.util.UUID

enum class TaskStatus {
    OPEN,
    DONE
}

enum class TaskPriority(val rank: Int) {
    LOW(1),
    MEDIUM(2),
    HIGH(3)
}

data class GeoPoint(
    val latitude: Double,
    val longitude: Double
)

data class TodoTask(
    val id: String = UUID.randomUUID().toString(),
    val userId: String = "local-user",
    val title: String,
    val notes: String = "",
    val status: TaskStatus = TaskStatus.OPEN,
    val scheduledStart: Instant? = null,
    val scheduledEnd: Instant? = null,
    val placeId: String? = null,
    val coordinates: GeoPoint? = null,
    val aiReason: String = "",
    val aiConfidence: Double = 0.0,
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant = Instant.now()
)

fun List<TodoTask>.forTaskList(): List<TodoTask> =
    filter { it.status == TaskStatus.OPEN }
        .sortedByDescending { it.createdAt }

