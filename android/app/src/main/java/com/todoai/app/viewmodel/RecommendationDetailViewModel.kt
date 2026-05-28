package com.todoai.app.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.todoai.app.model.NearbyPlace
import com.todoai.app.services.AndroidLocationService
import com.todoai.app.services.NearbyPlacesService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DetailUiState(
    val places: List<NearbyPlace> = emptyList(),
    val searchedTag: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

class RecommendationDetailViewModel(
    private val placesService: NearbyPlacesService,
    private val locationService: AndroidLocationService
) : ViewModel() {

    private val _uiState = MutableStateFlow(DetailUiState())
    val uiState: StateFlow<DetailUiState> = _uiState

    fun load(taskTitle: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val location = locationService.currentLocation()
            if (location == null) {
                _uiState.update { it.copy(isLoading = false, errorMessage = "Could not get your current location.") }
                return@launch
            }
            runCatching {
                placesService.searchNearby(taskTitle, location)
            }.onSuccess { (tag, places) ->
                _uiState.update { it.copy(places = places, searchedTag = tag, isLoading = false) }
            }.onFailure { e ->
                _uiState.update { it.copy(isLoading = false, errorMessage = e.message ?: "Could not find nearby places.") }
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }
}
