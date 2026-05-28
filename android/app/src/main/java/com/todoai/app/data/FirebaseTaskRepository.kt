package com.todoai.app.data

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestore
import com.todoai.app.model.GeoPoint
import com.todoai.app.model.TaskStatus
import com.todoai.app.model.TodoTask
import java.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.tasks.await

class FirebaseTaskRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : TaskRepository {
    private val _tasks = MutableStateFlow<List<TodoTask>>(emptyList())

    override val tasks: StateFlow<List<TodoTask>> = _tasks

    override suspend fun loadTasks() {
        val uid = currentUserId()
        val path = "users/$uid/tasks"
        val snapshot = try {
            firestore.collection("users")
                .document(uid)
                .collection("tasks")
                .get()
                .await()
        } catch (error: FirebaseFirestoreException) {
            throw error.withContext("load", path)
        }

        _tasks.value = snapshot.documents.mapNotNull { document ->
            document.data?.toTask(document.id, uid)
        }
    }

    override suspend fun save(task: TodoTask) {
        val uid = currentUserId()
        val path = "users/$uid/tasks/${task.id}"
        Log.i("FirebaseTaskRepository", "Saving task ${task.id} to $path")
        try {
            firestore.collection("users")
                .document(uid)
                .collection("tasks")
                .document(task.id)
                .set(task.toMap(uid))
                .await()
        } catch (error: FirebaseFirestoreException) {
            throw error.withContext("save", path)
        }
        runCatching { loadTasks() }
    }

    override suspend fun delete(task: TodoTask) {
        val uid = currentUserId()
        val path = "users/$uid/tasks/${task.id}"
        try {
            firestore.collection("users")
                .document(uid)
                .collection("tasks")
                .document(task.id)
                .delete()
                .await()
        } catch (error: FirebaseFirestoreException) {
            throw error.withContext("delete", path)
        }
        runCatching { loadTasks() }
    }

    override suspend fun updateStatus(taskId: String, status: TaskStatus) {
        val uid = currentUserId()
        val path = "users/$uid/tasks/$taskId"
        try {
            firestore.collection("users")
                .document(uid)
                .collection("tasks")
                .document(taskId)
                .update(mapOf("status" to status.name.lowercase(), "updatedAt" to Instant.now().toString()))
                .await()
        } catch (error: FirebaseFirestoreException) {
            throw error.withContext("update", path)
        }
        runCatching { loadTasks() }
    }

    private fun currentUserId(): String =
        auth.currentUser?.uid ?: error("Firebase sign-in is required before saving to Firestore")

    private fun Map<String, Any?>.toTask(id: String, uid: String): TodoTask =
        TodoTask(
            id = id,
            userId = this["userId"] as? String ?: uid,
            title = this["title"] as? String ?: "",
            notes = this["notes"] as? String ?: "",
            status = ((this["status"] as? String) ?: "open").uppercase().let(TaskStatus::valueOf),
            scheduledStart = (this["scheduledStart"] as? String)?.let(Instant::parse),
            scheduledEnd = (this["scheduledEnd"] as? String)?.let(Instant::parse),
            placeId = this["placeId"] as? String,
            coordinates = (this["coordinates"] as? Map<*, *>)?.let {
                GeoPoint(
                    latitude = (it["latitude"] as? Number)?.toDouble() ?: 0.0,
                    longitude = (it["longitude"] as? Number)?.toDouble() ?: 0.0
                )
            },
            aiReason = this["aiReason"] as? String ?: "",
            aiConfidence = (this["aiConfidence"] as? Number)?.toDouble() ?: 0.0,
            createdAt = (this["createdAt"] as? String)?.let(Instant::parse) ?: Instant.now(),
            updatedAt = (this["updatedAt"] as? String)?.let(Instant::parse) ?: Instant.now()
        )

    private fun TodoTask.toMap(uid: String): Map<String, Any?> =
        mapOf(
            "id" to id,
            "userId" to uid,
            "title" to title,
            "notes" to notes,
            "status" to status.name.lowercase(),
            "scheduledStart" to scheduledStart?.toString(),
            "scheduledEnd" to scheduledEnd?.toString(),
            "placeId" to placeId,
            "coordinates" to coordinates?.let {
                mapOf("latitude" to it.latitude, "longitude" to it.longitude)
            },
            "aiReason" to aiReason,
            "aiConfidence" to aiConfidence,
            "createdAt" to createdAt.toString(),
            "updatedAt" to Instant.now().toString()
        )

    private fun FirebaseFirestoreException.withContext(operation: String, path: String): IllegalStateException {
        val hint = if (code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
            "Deploy firestore.rules and make sure the signed-in user's UID matches the users/{userId} document."
        } else {
            "Check Firebase project config and network access."
        }
        return IllegalStateException("Firestore $operation failed at $path: ${message ?: code}. $hint", this)
    }
}
