package com.todoai.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.todoai.app.data.TaskRepository
import com.todoai.app.model.TodoTask
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AddTaskUiState(
    val taskText: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

class AddTaskViewModel(
    private val repository: TaskRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow(AddTaskUiState())
    val uiState: StateFlow<AddTaskUiState> = _uiState

    fun updateTaskText(value: String) {
        _uiState.update { it.copy(taskText = value) }
    }

    fun saveDirect() {
        viewModelScope.launch {
            val title = _uiState.value.taskText.trim()
            if (title.isBlank()) return@launch

            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            val task = TodoTask(
                title = title,
                notes = "",
            )

            runCatching {
                repository.save(task)
            }.onSuccess {
                _uiState.value = AddTaskUiState()
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = error.message ?: "Could not save this task."
                    )
                }
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }
}
