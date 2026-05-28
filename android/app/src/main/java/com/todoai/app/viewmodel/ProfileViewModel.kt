package com.todoai.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.todoai.app.data.TaskRepository
import com.todoai.app.model.TaskStatus
import com.todoai.app.model.TodoTask
import com.todoai.app.services.AuthService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

data class ProfileUiState(
    val displayName: String = "User",
    val email: String? = null,
    val activeTasks: Int = 0,
    val completedTasks: Int = 0,
    val completedPercentage: Int = 0,
    val completedTaskList: List<TodoTask> = emptyList(),
    val errorMessage: String? = null
)

class ProfileViewModel(
    private val repository: TaskRepository,
    private val authService: AuthService
) : ViewModel() {
    private val errorMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<ProfileUiState> =
        combine(authService.session, repository.tasks, errorMessage) { session, tasks, error ->
            val active = tasks.count { it.status == TaskStatus.OPEN }
            val completedTaskList = tasks
                .filter { it.status == TaskStatus.DONE }
                .sortedByDescending { it.updatedAt }
            val completed = completedTaskList.size
            val total = active + completed
            val percentage = if (total == 0) 0 else ((completed.toDouble() / total) * 100).roundToInt()
            val name = session?.displayName?.takeIf { it.isNotBlank() }
                ?: session?.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
                ?: "User"

            ProfileUiState(
                displayName = name,
                email = session?.email,
                activeTasks = active,
                completedTasks = completed,
                completedPercentage = percentage,
                completedTaskList = completedTaskList,
                errorMessage = error
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProfileUiState())

    fun load() {
        viewModelScope.launch {
            runCatching { repository.loadTasks() }
                .onFailure { errorMessage.value = it.message ?: "Could not load profile statistics." }
        }
    }

    fun signOut() {
        authService.signOut()
    }

    fun clearError() {
        errorMessage.value = null
    }
}
