package com.todoai.app.data

import android.content.Context
import com.todoai.app.model.GeoPoint
import com.todoai.app.model.TaskStatus
import com.todoai.app.model.TodoTask
import java.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

class LocalTaskRepository(context: Context) : TaskRepository {
    private val preferences = context.getSharedPreferences("todoai.tasks", Context.MODE_PRIVATE)
    private val _tasks = MutableStateFlow<List<TodoTask>>(emptyList())

    override val tasks: StateFlow<List<TodoTask>> = _tasks

    override suspend fun loadTasks() {
        val raw = preferences.getString(KEY_TASKS, null)
        _tasks.value = raw?.let(::decodeTasks) ?: emptyList()
    }

    override suspend fun save(task: TodoTask) {
        val updated = task.copy(updatedAt = Instant.now())
        _tasks.value = _tasks.value.filterNot { it.id == updated.id } + updated
        persist()
    }

    override suspend fun delete(task: TodoTask) {
        _tasks.value = _tasks.value.filterNot { it.id == task.id }
        persist()
    }

    override suspend fun updateStatus(taskId: String, status: TaskStatus) {
        _tasks.value = _tasks.value.map {
            if (it.id == taskId) it.copy(status = status, updatedAt = Instant.now()) else it
        }
        persist()
    }

    private fun persist() {
        preferences.edit().putString(KEY_TASKS, encodeTasks(_tasks.value).toString()).apply()
    }

    private fun encodeTasks(tasks: List<TodoTask>): JSONArray =
        JSONArray(tasks.map { task ->
            JSONObject()
                .put("id", task.id)
                .put("userId", task.userId)
                .put("title", task.title)
                .put("notes", task.notes)
                .put("status", task.status.name)
                .put("scheduledStart", task.scheduledStart?.toString())
                .put("scheduledEnd", task.scheduledEnd?.toString())
                .put("placeId", task.placeId)
                .put("coordinates", task.coordinates?.let { JSONObject().put("latitude", it.latitude).put("longitude", it.longitude) })
                .put("aiReason", task.aiReason)
                .put("aiConfidence", task.aiConfidence)
                .put("createdAt", task.createdAt.toString())
                .put("updatedAt", task.updatedAt.toString())
        })

    private fun decodeTasks(raw: String): List<TodoTask> {
        val array = JSONArray(raw)
        return buildList {
            for (index in 0 until array.length()) {
                val item = array.getJSONObject(index)
                val coordinates = item.optJSONObject("coordinates")?.let {
                    GeoPoint(it.getDouble("latitude"), it.getDouble("longitude"))
                }
                add(
                    TodoTask(
                        id = item.getString("id"),
                        userId = item.optString("userId", "local-user"),
                        title = item.getString("title"),
                        notes = item.optString("notes"),
                        status = TaskStatus.valueOf(item.optString("status", TaskStatus.OPEN.name)),
                        scheduledStart = item.optNullableInstant("scheduledStart"),
                        scheduledEnd = item.optNullableInstant("scheduledEnd"),
                        placeId = item.optString("placeId").ifBlank { null },
                        coordinates = coordinates,
                        aiReason = item.optString("aiReason"),
                        aiConfidence = item.optDouble("aiConfidence", 0.0),
                        createdAt = item.optNullableInstant("createdAt") ?: Instant.now(),
                        updatedAt = item.optNullableInstant("updatedAt") ?: Instant.now()
                    )
                )
            }
        }
    }

    private fun JSONObject.optNullableInstant(name: String): Instant? =
        optString(name).takeIf { it.isNotBlank() && it != "null" }?.let(Instant::parse)

    private companion object {
        const val KEY_TASKS = "tasks"
    }
}

