package com.todoai.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.todoai.app.data.TaskRepository
import com.todoai.app.model.AvailabilitySource
import com.todoai.app.model.AvailabilityWindow
import com.todoai.app.model.TaskRecommendation
import com.todoai.app.services.AiTaskService
import com.todoai.app.services.AndroidLocationService
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FreeTimeAssistantUiState(
    val prompt: String = "",
    val recommendations: List<TaskRecommendation> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

class FreeTimeAssistantViewModel(
    private val repository: TaskRepository,
    private val aiTaskService: AiTaskService,
    private val locationService: AndroidLocationService
) : ViewModel() {
    private val _uiState = MutableStateFlow(FreeTimeAssistantUiState())
    val uiState: StateFlow<FreeTimeAssistantUiState> = _uiState

    fun updatePrompt(value: String) {
        _uiState.update { it.copy(prompt = value) }
    }

    fun ask() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }

            runCatching {
                repository.loadTasks()
                val state = _uiState.value
                val window = state.availabilityWindow()
                aiTaskService.rankTasksForFreeTime(
                    window = window,
                    tasks = repository.tasks.value,
                    currentLocation = locationService.currentLocation()
                )
            }.onSuccess { recommendations ->
                _uiState.update { it.copy(recommendations = recommendations, isLoading = false) }
            }.onFailure { e ->
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Could not rank tasks for this free time.") }
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun FreeTimeAssistantUiState.availabilityWindow(): AvailabilityWindow {
        val zone = ZoneId.systemDefault()
        val isTomorrow = prompt.lowercase().contains("tomorrow")
        val targetDate = when {
            isTomorrow -> LocalDate.now(zone).plusDays(1)
            else -> LocalDate.now(zone)
        }
        val start = targetDate.atTime(if (isTomorrow) LocalTime.of(9, 0) else LocalTime.now(zone))
            .atZone(zone)
            .toInstant()
        val end = start.plus(Duration.ofHours(if ("2 hour" in prompt.lowercase()) 2L else 1L))

        return AvailabilityWindow(
            source = AvailabilitySource.PROMPT,
            start = start,
            end = end,
            locationContext = ""
        )
    }
}
