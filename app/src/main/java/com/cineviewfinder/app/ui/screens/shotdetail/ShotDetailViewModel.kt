package com.cineviewfinder.app.ui.screens.shotdetail

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cineviewfinder.app.data.local.entity.ShotAnnotation
import com.cineviewfinder.app.data.local.entity.ShotEntity
import com.cineviewfinder.app.data.local.entity.ShotMetadata
import com.cineviewfinder.app.data.repository.StoryboardRepository
import com.cineviewfinder.app.domain.model.GpsFormat
import com.cineviewfinder.app.util.export.ShotExporter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ShotDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: StoryboardRepository
) : ViewModel() {

    val shotId: Long = checkNotNull(savedStateHandle["shotId"])

    val shot: StateFlow<ShotEntity?> = repository.observeShotById(shotId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), null)

    private val _showHudOverlay = MutableStateFlow(true)
    val showHudOverlay: StateFlow<Boolean> = _showHudOverlay.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    fun toggleHudOverlay() {
        _showHudOverlay.value = !_showHudOverlay.value
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun saveShotChanges(updatedAnnotation: ShotAnnotation, updatedMetadata: ShotMetadata) {
        val current = shot.value ?: return
        viewModelScope.launch {
            repository.updateShot(
                current.copy(
                    annotation = updatedAnnotation,
                    metadata = updatedMetadata
                )
            )
            _feedbackMessage.value = "Plan enregistré"
        }
    }

    fun deleteShot(onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deleteShot(shotId)
            onDeleted()
        }
    }

    fun exportSlate(context: Context, gpsFormat: GpsFormat) {
        val current = shot.value ?: return
        viewModelScope.launch {
            val projectTitle = repository.observeProjectById(current.projectId).firstOrNull()?.title ?: "Projet"
            val file = ShotExporter.exportShotWithSlate(context, projectTitle, current, gpsFormat)
            if (file != null) {
                ShotExporter.shareFile(context, file, "image/jpeg", "Partager le plan avec slate")
            } else {
                _feedbackMessage.value = "Échec de l'export du plan"
            }
        }
    }
}
