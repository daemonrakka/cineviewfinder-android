package com.cineviewfinder.app.ui.screens.projects

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cineviewfinder.app.data.local.entity.ProjectWithStats
import com.cineviewfinder.app.data.repository.StoryboardRepository
import com.cineviewfinder.app.util.security.ProjectSecurityManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ProjectListViewModel @Inject constructor(
    private val repository: StoryboardRepository,
    private val securityManager: ProjectSecurityManager
) : ViewModel() {

    val projects: StateFlow<List<ProjectWithStats>> = repository.observeProjectsWithStats()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList()
        )

    val canUseBiometrics: Boolean
        get() = securityManager.canUseBiometrics()

    private val _unlockError = MutableStateFlow<String?>(null)
    val unlockError: StateFlow<String?> = _unlockError.asStateFlow()

    fun clearUnlockError() {
        _unlockError.value = null
    }

    fun createProject(title: String, description: String, password: String?) {
        if (title.isBlank()) return
        viewModelScope.launch {
            repository.createProject(title, description, password)
        }
    }

    fun renameProject(projectId: Long, newTitle: String) {
        if (newTitle.isBlank()) return
        viewModelScope.launch {
            repository.renameProject(projectId, newTitle)
        }
    }

    fun updateProjectPassword(projectId: Long, newPassword: String?) {
        viewModelScope.launch {
            repository.updateProjectPassword(projectId, newPassword)
        }
    }

    fun duplicateProject(projectId: Long) {
        viewModelScope.launch {
            repository.duplicateProject(projectId)
        }
    }

    fun deleteProject(projectId: Long) {
        viewModelScope.launch {
            repository.deleteProject(projectId)
        }
    }

    fun verifyPasswordAndUnlock(
        projectId: Long,
        candidate: String,
        onUnlocked: () -> Unit
    ) {
        viewModelScope.launch {
            val valid = repository.verifyProjectPassword(projectId, candidate)
            if (valid) {
                _unlockError.value = null
                onUnlocked()
            } else {
                _unlockError.value = "Mot de passe incorrect"
            }
        }
    }
}
