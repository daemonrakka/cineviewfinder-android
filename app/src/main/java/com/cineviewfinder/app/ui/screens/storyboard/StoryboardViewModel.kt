package com.cineviewfinder.app.ui.screens.storyboard

import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cineviewfinder.app.data.local.entity.ProjectEntity
import com.cineviewfinder.app.data.local.entity.ShotEntity
import com.cineviewfinder.app.data.repository.StoryboardRepository
import com.cineviewfinder.app.domain.model.GpsFormat
import com.cineviewfinder.app.util.export.ShotExporter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class StoryboardViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: StoryboardRepository
) : ViewModel() {

    val projectId: Long = checkNotNull(savedStateHandle["projectId"])

    val project: StateFlow<ProjectEntity?> = repository.observeProjectById(projectId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), null)

    val shots: StateFlow<List<ShotEntity>> = repository.observeShotsForProject(projectId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun persistReorderedShots(reordered: List<ShotEntity>, autoRenumber: Boolean) {
        viewModelScope.launch {
            repository.reorderShots(projectId, reordered, autoRenumber)
        }
    }

    fun deleteShot(shotId: Long) {
        viewModelScope.launch {
            repository.deleteShot(shotId)
        }
    }

    fun importFromGallery(uri: Uri) {
        viewModelScope.launch {
            val id = repository.importShotFromGallery(projectId, uri)
            if (id != null) {
                _statusMessage.value = "Plan importé avec métadonnées EXIF"
            } else {
                _statusMessage.value = "Impossible d'importer l'image sélectionnée"
            }
        }
    }

    fun exportPdf(context: Context, gpsFormat: GpsFormat) {
        val currentProject = project.value ?: return
        val currentShots = shots.value
        if (currentShots.isEmpty()) {
            _statusMessage.value = "Aucun plan à exporter"
            return
        }
        viewModelScope.launch {
            val file = ShotExporter.exportStoryboardPdf(context, currentProject, currentShots, gpsFormat)
            if (file != null) {
                ShotExporter.shareFile(context, file, "application/pdf", "Exporter le storyboard PDF")
            } else {
                _statusMessage.value = "Erreur lors de la génération du PDF"
            }
        }
    }
}
