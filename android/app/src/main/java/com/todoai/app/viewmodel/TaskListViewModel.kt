package com.todoai.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.todoai.app.data.TaskRepository
import com.todoai.app.model.TaskStatus
import com.todoai.app.model.TodoTask
import com.todoai.app.model.forTaskList
import com.todoai.app.services.AndroidCalendarService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TaskListUiState(
    val tasks: List<TodoTask> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

class TaskListViewModel(
    private val repository: TaskRepository,
    private val calendarService: AndroidCalendarService
) : ViewModel() {
    private val loading = MutableStateFlow(false)
    private val errorMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<TaskListUiState> =
        combine(repository.tasks, loading, errorMessage) { tasks, isLoading, error ->
            TaskListUiState(
                tasks = tasks.forTaskList(),
                isLoading = isLoading,
                errorMessage = error
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TaskListUiState())

    fun load() {
        viewModelScope.launch {
            loading.value = true
            runCatching { repository.loadTasks() }
                .onFailure { e -> errorMessage.value = e.message ?: "Could not load tasks." }
            loading.value = false
        }
    }

    fun complete(task: TodoTask) {
        viewModelScope.launch {
            runCatching { repository.updateStatus(task.id, TaskStatus.DONE) }
                .onFailure { errorMessage.value = "Could not update the task." }
        }
    }

    fun delete(task: TodoTask) {
        viewModelScope.launch {
            runCatching { repository.delete(task) }
                .onFailure { e -> errorMessage.value = e.message ?: "Could not delete the task." }
        }
    }

    fun addToCalendar(task: TodoTask) {
        calendarService.createEvent(task)
    }

    fun clearError() {
        errorMessage.value = null
    }
}
