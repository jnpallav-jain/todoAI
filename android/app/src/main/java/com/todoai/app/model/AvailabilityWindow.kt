package com.todoai.app.model

import java.time.Duration
import java.time.Instant
import java.util.UUID

enum class AvailabilitySource {
    PROMPT,
    CALENDAR,
    MANUAL
}

data class AvailabilityWindow(
    val id: String = UUID.randomUUID().toString(),
    val source: AvailabilitySource,
    val start: Instant,
    val end: Instant,
    val locationContext: String = ""
) {
    val durationMinutes: Long
        get() = Duration.between(start, end).toMinutes().coerceAtLeast(0)
}

