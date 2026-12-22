package org.voixdunucleaire.faceaunucleaire.quiz.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.voixdunucleaire.faceaunucleaire.quiz.data.QuizRepository
import org.voixdunucleaire.faceaunucleaire.quiz.data.prefs.QuestionPoolMode
import org.voixdunucleaire.faceaunucleaire.quiz.data.prefs.UserPreferences
import org.voixdunucleaire.faceaunucleaire.quiz.data.sync.SyncResult
import org.voixdunucleaire.faceaunucleaire.quiz.domain.PoolStats

data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val poolStats: PoolStats = PoolStats(),
    val isSyncing: Boolean = false,
    val statusBanner: String? = null,
    val isStatusError: Boolean = false
)

class SettingsViewModel(
    private val repository: QuizRepository
) : ViewModel() {

    private val isSyncing = MutableStateFlow(false)
    private val bannerState = MutableStateFlow<Pair<String?, Boolean>>(null to false)

    init {
        viewModelScope.launch {
            repository.ensureInitialized()
        }
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        repository.preferencesFlow,
        repository.poolStatsFlow,
        isSyncing,
        bannerState
    ) { prefs, stats, syncing, banner ->
        SettingsUiState(
            preferences = prefs,
            poolStats = stats,
            isSyncing = syncing,
            statusBanner = banner.first,
            isStatusError = banner.second
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState()
    )

    fun setPoolMode(mode: QuestionPoolMode) {
        viewModelScope.launch {
            repository.setPoolMode(mode)
        }
    }

    fun syncNow() {
        if (isSyncing.value) return
        viewModelScope.launch {
            isSyncing.value = true
            bannerState.value = null to false
            when (val result = repository.syncWithPublicSite()) {
                is SyncResult.Success -> {
                    val msg = buildString {
                        append("Synchronisation réussie : ${result.totalRemoteSheets} fiches vérifiées.")
                        if (result.updatedCount > 0) append(" ${result.updatedCount} mise(s) à jour.")
                        if (result.newlyDiscoveredCount > 0) {
                            append(" ${result.newlyDiscoveredCount} nouvelle(s) fiche(s) importée(s) (en attente de QCM).")
                        }
                    }
                    bannerState.value = msg to false
                }
                is SyncResult.Failure -> {
                    bannerState.value = result.messageFr to true
                }
            }
            isSyncing.value = false
        }
    }

    fun resetProgress() {
        viewModelScope.launch {
            repository.resetAllProgress()
            bannerState.value = "Historique et scores réinitialisés." to false
        }
    }

    class Factory(private val repository: QuizRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SettingsViewModel(repository) as T
    }
}
