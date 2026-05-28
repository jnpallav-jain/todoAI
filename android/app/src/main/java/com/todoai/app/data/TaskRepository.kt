package com.todoai.app.data

import com.todoai.app.model.TaskStatus
import com.todoai.app.model.TodoTask
import kotlinx.coroutines.flow.StateFlow

interface TaskRepository {
    val tasks: StateFlow<List<TodoTask>>

    suspend fun loadTasks()
    suspend fun save(task: TodoTask)
    suspend fun delete(task: TodoTask)
    suspend fun updateStatus(taskId: String, status: TaskStatus)
}

