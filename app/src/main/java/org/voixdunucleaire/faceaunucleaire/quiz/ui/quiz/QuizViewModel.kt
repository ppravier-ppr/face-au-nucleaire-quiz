package org.voixdunucleaire.faceaunucleaire.quiz.ui.quiz

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.voixdunucleaire.faceaunucleaire.quiz.data.QuizRepository
import org.voixdunucleaire.faceaunucleaire.quiz.data.RecordedAnswerInput
import org.voixdunucleaire.faceaunucleaire.quiz.data.prefs.QuestionPoolMode
import org.voixdunucleaire.faceaunucleaire.quiz.domain.PreparedQuiz
import org.voixdunucleaire.faceaunucleaire.quiz.domain.PreparedQuizQuestion
import org.voixdunucleaire.faceaunucleaire.quiz.domain.QuizGrade

data class QuizUiState(
    val isLoading: Boolean = true,
    val poolMode: QuestionPoolMode = QuestionPoolMode.NEW_ONLY,
    val preparedQuiz: PreparedQuiz? = null,
    val currentQuestionIndex: Int = 0,
    val selectedDisplayIndex: Int? = null,
    val answeredInputs: List<RecordedAnswerInput> = emptyList(),
    val completedGrade: QuizGrade? = null,
    val isSheetSummaryExpanded: Boolean = false
) {
    val currentQuestion: PreparedQuizQuestion?
        get() = preparedQuiz?.questions?.getOrNull(currentQuestionIndex)

    val isCurrentAnswered: Boolean
        get() = selectedDisplayIndex != null

    val isLastQuestion: Boolean
        get() = preparedQuiz != null && currentQuestionIndex >= preparedQuiz.questions.lastIndex
}

class QuizViewModel(
    private val repository: QuizRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(QuizUiState())
    val uiState: StateFlow<QuizUiState> = _uiState.asStateFlow()

    private val saveMutex = Mutex()
    private var sessionSaved = false
    private var saveJob: Job? = null

    init {
        viewModelScope.launch {
            startNewQuiz()
            repository.preferencesFlow
                .map { it.poolMode }
                .distinctUntilChanged()
                .collect { newMode ->
                    val current = _uiState.value
                    val hasUnstartedQuiz = !current.isLoading &&
                        current.selectedDisplayIndex == null &&
                        current.answeredInputs.isEmpty() &&
                        current.completedGrade == null
                    if (hasUnstartedQuiz && current.poolMode != newMode) {
                        startNewQuiz(modeOverride = newMode)
                    } else {
                        _uiState.update { it.copy(poolMode = newMode) }
                    }
                }
        }
    }

    fun startNewQuiz(modeOverride: QuestionPoolMode? = null) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            saveJob?.join()
            if (modeOverride != null) {
                repository.setPoolMode(modeOverride)
            }
            val prepared = repository.prepareNewQuiz(modeOverride = modeOverride)
            sessionSaved = false
            _uiState.value = QuizUiState(
                isLoading = false,
                poolMode = prepared.mode,
                preparedQuiz = prepared,
                currentQuestionIndex = 0,
                selectedDisplayIndex = null,
                answeredInputs = emptyList(),
                completedGrade = null,
                isSheetSummaryExpanded = false
            )
        }
    }

    fun selectAnswer(displayIndex: Int) {
        val state = _uiState.value
        if (state.selectedDisplayIndex != null || state.completedGrade != null) return
        val question = state.currentQuestion ?: return
        if (displayIndex !in question.displayChoices.indices) return
        _uiState.update { it.copy(selectedDisplayIndex = displayIndex) }
    }

    fun toggleSheetSummaryExpanded() {
        _uiState.update { it.copy(isSheetSummaryExpanded = !it.isSheetSummaryExpanded) }
    }

    fun advanceOrFinish() {
        val state = _uiState.value
        val quiz = state.preparedQuiz ?: return
        val question = state.currentQuestion ?: return
        val selected = state.selectedDisplayIndex ?: return

        val updatedAnswers = state.answeredInputs + RecordedAnswerInput(
            question = question,
            selectedDisplayIndex = selected
        )

        if (state.currentQuestionIndex + 1 < quiz.questions.size) {
            _uiState.update {
                it.copy(
                    currentQuestionIndex = it.currentQuestionIndex + 1,
                    selectedDisplayIndex = null,
                    answeredInputs = updatedAnswers,
                    isSheetSummaryExpanded = false
                )
            }
        } else {
            val grade = repository.gradeAnswers(updatedAnswers)
            _uiState.update {
                it.copy(
                    answeredInputs = updatedAnswers,
                    completedGrade = grade,
                    isSheetSummaryExpanded = false
                )
            }
            persistCompletedQuizOnce(quiz.mode, updatedAnswers)
        }
    }

    private fun persistCompletedQuizOnce(
        mode: QuestionPoolMode,
        answers: List<RecordedAnswerInput>
    ) {
        saveJob = viewModelScope.launch {
            saveMutex.withLock {
                if (sessionSaved) return@withLock
                repository.saveCompletedQuiz(mode = mode, answers = answers)
                sessionSaved = true
            }
        }
    }

    fun switchPoolModeAndStart(mode: QuestionPoolMode) {
        startNewQuiz(modeOverride = mode)
    }

    fun resetProgressAndStartNew() {
        viewModelScope.launch {
            saveJob?.join()
            repository.resetAllProgress()
            startNewQuiz(modeOverride = QuestionPoolMode.NEW_ONLY)
        }
    }

    class Factory(private val repository: QuizRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            QuizViewModel(repository) as T
    }
}
