package com.todoai.app.services

import android.content.ContentValues
import android.content.Context
import android.provider.CalendarContract
import com.todoai.app.model.AvailabilitySource
import com.todoai.app.model.AvailabilityWindow
import com.todoai.app.model.TodoTask
import java.time.Instant

class AndroidCalendarService(private val context: Context) {
    fun busyWindows(start: Instant, end: Instant): List<AvailabilityWindow> =
        runCatching {
            val projection = arrayOf(
                CalendarContract.Events.DTSTART,
                CalendarContract.Events.DTEND,
                CalendarContract.Events.EVENT_LOCATION
            )
            val selection = "${CalendarContract.Events.DTSTART} >= ? AND ${CalendarContract.Events.DTSTART} <= ?"
            val args = arrayOf(start.toEpochMilli().toString(), end.toEpochMilli().toString())

            context.contentResolver.query(
                CalendarContract.Events.CONTENT_URI,
                projection,
                selection,
                args,
                "${CalendarContract.Events.DTSTART} ASC"
            )?.use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        val eventStart = Instant.ofEpochMilli(cursor.getLong(0))
                        val eventEnd = Instant.ofEpochMilli(cursor.getLong(1))
                        val location = cursor.getString(2).orEmpty()
                        add(AvailabilityWindow(source = AvailabilitySource.CALENDAR, start = eventStart, end = eventEnd, locationContext = location))
                    }
                }
            }.orEmpty()
        }.getOrDefault(emptyList())

    fun createEvent(task: TodoTask) {
        val start = task.scheduledStart ?: return
        val end = task.scheduledEnd ?: start.plusSeconds(3600)
        val values = ContentValues().apply {
            put(CalendarContract.Events.DTSTART, start.toEpochMilli())
            put(CalendarContract.Events.DTEND, end.toEpochMilli())
            put(CalendarContract.Events.TITLE, task.title)
            put(CalendarContract.Events.DESCRIPTION, task.notes)
            put(CalendarContract.Events.CALENDAR_ID, 1)
            put(CalendarContract.Events.EVENT_TIMEZONE, java.util.TimeZone.getDefault().id)
        }

        runCatching {
            context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, values)
        }
    }
}

