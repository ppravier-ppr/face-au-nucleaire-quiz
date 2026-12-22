package org.voixdunucleaire.faceaunucleaire.quiz.domain

import org.voixdunucleaire.faceaunucleaire.quiz.data.prefs.QuestionPoolMode

data class PreparedQuizQuestion(
    val questionId: String,
    val factSheetId: Int,
    val factSheetTitle: String,
    val factSheetVerdict: String,
    val factSheetCategory: String,
    val factSheetSummaryShort: String,
    val factSheetUrl: String,
    val prompt: String,
    val displayChoices: List<String>,
    val correctDisplayIndex: Int,
    val explanation: String,
    val wasPreviouslyWrong: Boolean,
    val timesSeenBefore: Int
)

sealed interface PoolNotice {
    data object None : PoolNotice
    data object NoNewQuestionsLeft : PoolNotice
    data object NoHistoryYet : PoolNotice
    data object NoQuestionsInCatalog : PoolNotice
    data class FewerThanRequested(
        val availableCount: Int,
        val requestedCount: Int
    ) : PoolNotice
}

data class PreparedQuiz(
    val mode: QuestionPoolMode,
    val questions: List<PreparedQuizQuestion>,
    val requestedCount: Int = 10,
    val poolNotice: PoolNotice = PoolNotice.None
)

data class PoolStats(
    val totalFactSheets: Int = 0,
    val totalQuestions: Int = 0,
    val seenQuestions: Int = 0,
    val unseenQuestions: Int = 0,
    val currentlyWrongQuestions: Int = 0,
    val pastWrongQuestions: Int = 0
)

data class QuizGrade(
    val correctCount: Int,
    val totalCount: Int,
    val percentage: Int,
    val labelFr: String,
    val encouragementFr: String
)
