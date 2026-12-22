package org.voixdunucleaire.faceaunucleaire.quiz.ui.history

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
import org.voixdunucleaire.faceaunucleaire.quiz.data.local.QuizSessionWithAnswers
import org.voixdunucleaire.faceaunucleaire.quiz.domain.PoolStats
import kotlin.math.roundToInt

data class HistoryUiState(
    val sessions: List<QuizSessionWithAnswers> = emptyList(),
    val poolStats: PoolStats = PoolStats(),
    val totalQuizzes: Int = 0,
    val averagePercent: Int = 0,
    val bestPercent: Int = 0,
    val selectedSession: QuizSessionWithAnswers? = null
)

class HistoryViewModel(
    private val repository: QuizRepository
) : ViewModel() {

    private val selectedSessionId = MutableStateFlow<Long?>(null)

    init {
        viewModelScope.launch {
            repository.ensureInitialized()
        }
    }

    val uiState: StateFlow<HistoryUiState> = combine(
        repository.sessionsFlow,
        repository.poolStatsFlow,
        selectedSessionId
    ) { sessions, poolStats, openId ->
        val percentages = sessions.mapNotNull { item ->
            val total = item.session.totalQuestions
            if (total > 0) ((item.session.score.toDouble() / total) * 100.0).roundToInt() else null
        }
        HistoryUiState(
            sessions = sessions,
            poolStats = poolStats,
            totalQuizzes = sessions.size,
            averagePercent = if (percentages.isEmpty()) 0 else percentages.average().roundToInt(),
            bestPercent = percentages.maxOrNull() ?: 0,
            selectedSession = sessions.firstOrNull { it.session.sessionId == openId }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HistoryUiState()
    )

    fun openSessionDetail(sessionId: Long) {
        selectedSessionId.value = sessionId
    }

    fun closeSessionDetail() {
        selectedSessionId.value = null
    }

    class Factory(private val repository: QuizRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            HistoryViewModel(repository) as T
    }
}
