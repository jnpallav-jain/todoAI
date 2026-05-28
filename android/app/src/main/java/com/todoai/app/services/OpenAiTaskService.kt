package com.todoai.app.services

import com.todoai.app.model.AiTaskSuggestion
import com.todoai.app.model.AvailabilityWindow
import com.todoai.app.model.GeoPoint
import com.todoai.app.model.TaskRecommendation
import com.todoai.app.model.TaskStatus
import com.todoai.app.model.TodoTask
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

class OpenAiTaskService(private val apiKey: String) : AiTaskService {

    private val client = OkHttpClient()
    private val jsonMedia = "application/json".toMediaType()

    override suspend fun suggestTaskDetails(
        taskText: String,
        userContext: Map<String, String>
    ): AiTaskSuggestion = withContext(Dispatchers.IO) {
        val prompt = """
            Parse this task and return JSON with these exact fields:
            title (string, max 70 chars), notes (string).
            Return only valid JSON, no markdown or extra text.
            Task: "$taskText"
        """.trimIndent()

        val response = chatCompletion(prompt)
        val obj = JSONObject(response)
        AiTaskSuggestion(
            title = obj.optString("title", taskText.take(70)),
            notes = obj.optString("notes", ""),
            scheduledStart = null,
            scheduledEnd = null,
            placeId = null,
            coordinates = null,
            aiReason = "Suggested by OpenAI based on task wording.",
            aiConfidence = 0.85
        )
    }

    override suspend fun rankTasksForFreeTime(
        window: AvailabilityWindow,
        tasks: List<TodoTask>,
        currentLocation: GeoPoint?
    ): List<TaskRecommendation> = withContext(Dispatchers.IO) {
        val openTasks = tasks.filter { it.status == TaskStatus.OPEN }
        if (openTasks.isEmpty()) return@withContext emptyList()

        val taskList = openTasks.mapIndexed { i, t ->
            "${i + 1}. id=${t.id} | \"${t.title}\""
        }.joinToString("\n")

        val prompt = """
            You are a task prioritization assistant. The user has ${window.durationMinutes} minutes free.
            Rank the tasks below that best fit this time window. Prefer tasks whose estimated time fits.
            Return a JSON array only (no markdown): [{"taskId":"...","reason":"..."}]
            Return at most 5 tasks. Only use task IDs from the list.

            Tasks:
            $taskList
        """.trimIndent()

        val response = chatCompletion(prompt)
        val array = JSONArray(response)
        val taskById = openTasks.associateBy { it.id }

        (0 until array.length()).mapNotNull { i ->
            val item = array.getJSONObject(i)
            val task = taskById[item.optString("taskId")] ?: return@mapNotNull null
            TaskRecommendation(
                taskId = task.id,
                title = task.title,
                scheduledStart = task.scheduledStart,
                scheduledEnd = task.scheduledEnd,
                coordinates = task.coordinates,
                score = array.length() - i,
                reason = item.optString("reason", "Recommended for this time window.")
            )
        }
    }

    private fun chatCompletion(prompt: String): String {
        val body = JSONObject().apply {
            put("model", "gpt-4o-mini")
            put("messages", JSONArray().put(
                JSONObject().put("role", "user").put("content", prompt)
            ))
            put("temperature", 0.3)
        }.toString().toRequestBody(jsonMedia)

        val request = Request.Builder()
            .url("https://api.openai.com/v1/chat/completions")
            .header("Authorization", "Bearer $apiKey")
            .post(body)
            .build()

        val response = client.newCall(request).execute()
        val responseBody = response.body?.string() ?: throw Exception("Empty response from OpenAI")
        if (!response.isSuccessful) throw Exception("OpenAI error ${response.code}: $responseBody")

        return JSONObject(responseBody)
            .getJSONArray("choices")
            .getJSONObject(0)
            .getJSONObject("message")
            .getString("content")
            .trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
    }
}
