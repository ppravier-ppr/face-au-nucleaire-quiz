package org.voixdunucleaire.faceaunucleaire.quiz.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import org.voixdunucleaire.faceaunucleaire.quiz.data.catalog.CatalogSeeder
import org.voixdunucleaire.faceaunucleaire.quiz.data.local.CatalogDao
import org.voixdunucleaire.faceaunucleaire.quiz.data.local.HistoryDao
import org.voixdunucleaire.faceaunucleaire.quiz.data.local.QuestionHistoryEntity
import org.voixdunucleaire.faceaunucleaire.quiz.data.local.QuizSessionEntity
import org.voixdunucleaire.faceaunucleaire.quiz.data.local.QuizSessionWithAnswers
import org.voixdunucleaire.faceaunucleaire.quiz.data.local.SessionAnswerEntity
import org.voixdunucleaire.faceaunucleaire.quiz.data.prefs.QuestionPoolMode
import org.voixdunucleaire.faceaunucleaire.quiz.data.prefs.UserPreferences
import org.voixdunucleaire.faceaunucleaire.quiz.data.prefs.UserPreferencesRepository
import org.voixdunucleaire.faceaunucleaire.quiz.data.sync.FaceAuNucleaireSyncService
import org.voixdunucleaire.faceaunucleaire.quiz.data.sync.SyncResult
import org.voixdunucleaire.faceaunucleaire.quiz.domain.GradingUseCase
import org.voixdunucleaire.faceaunucleaire.quiz.domain.PoolStats
import org.voixdunucleaire.faceaunucleaire.quiz.domain.PreparedQuiz
import org.voixdunucleaire.faceaunucleaire.quiz.domain.PreparedQuizQuestion
import org.voixdunucleaire.faceaunucleaire.quiz.domain.QuizBuilderUseCase
import org.voixdunucleaire.faceaunucleaire.quiz.domain.QuizGrade

data class RecordedAnswerInput(
    val question: PreparedQuizQuestion,
    val selectedDisplayIndex: Int
) {
    val isCorrect: Boolean get() = selectedDisplayIndex == question.correctDisplayIndex
}

class QuizRepository(
    private val catalogDao: CatalogDao,
    private val historyDao: HistoryDao,
    private val seeder: CatalogSeeder,
    private val prefs: UserPreferencesRepository,
    private val syncService: FaceAuNucleaireSyncService,
    private val quizBuilder: QuizBuilderUseCase = QuizBuilderUseCase(),
    private val gradingUseCase: GradingUseCase = GradingUseCase()
) {
    val preferencesFlow: Flow<UserPreferences> = prefs.preferences

    val sessionsFlow: Flow<List<QuizSessionWithAnswers>> = historyDao.observeSessionsWithAnswers()

    val poolStatsFlow: Flow<PoolStats> = combine(
        catalogDao.observeFactSheetCount(),
        catalogDao.observeActiveQuestions(),
        historyDao.observeAllHistory()
    ) { sheetCount, activeQuestions, historyList ->
        val activeIds = activeQuestions.mapTo(HashSet()) { it.id }
        val activeHistory = historyList.filter { it.questionId in activeIds }
        val seenCount = activeHistory.count { it.timesSeen > 0 }
        val currentlyWrongCount = activeHistory.count { it.timesSeen > 0 && !it.lastWasCorrect }
        val pastWrongCount = activeHistory.count { it.timesSeen > 0 && it.timesWrong > 0 }
        PoolStats(
            totalFactSheets = sheetCount,
            totalQuestions = activeQuestions.size,
            seenQuestions = seenCount,
            unseenQuestions = (activeQuestions.size - seenCount).coerceAtLeast(0),
            currentlyWrongQuestions = currentlyWrongCount,
            pastWrongQuestions = pastWrongCount
        )
    }

    suspend fun ensureInitialized() {
        seeder.ensureSeeded()
    }

    suspend fun currentPoolMode(): QuestionPoolMode = prefs.currentPreferences().poolMode

    suspend fun setPoolMode(mode: QuestionPoolMode) {
        prefs.setPoolMode(mode)
    }

    suspend fun prepareNewQuiz(
        modeOverride: QuestionPoolMode? = null,
        quizSize: Int = QuizBuilderUseCase.DEFAULT_QUIZ_SIZE
    ): PreparedQuiz {
        ensureInitialized()
        val mode = modeOverride ?: prefs.currentPreferences().poolMode
        val sheets = catalogDao.getAllFactSheets().associateBy { it.id }
        val questions = catalogDao.getActiveQuestions()
        val history = historyDao.getAllHistory().associateBy { it.questionId }
        return quizBuilder.buildQuiz(
            mode = mode,
            questions = questions,
            factSheetsById = sheets,
            historyByQuestionId = history,
            quizSize = quizSize
        )
    }

    fun gradeAnswers(answers: List<RecordedAnswerInput>): QuizGrade {
        val correctCount = answers.count { it.isCorrect }
        return gradingUseCase.grade(correctCount = correctCount, totalCount = answers.size)
    }

    suspend fun saveCompletedQuiz(
        mode: QuestionPoolMode,
        answers: List<RecordedAnswerInput>,
        completedAtMillis: Long = System.currentTimeMillis()
    ): QuizGrade {
        val grade = gradeAnswers(answers)
        val questionIds = answers.map { it.question.questionId }
        val existingHistory = historyDao.getHistoryForIds(questionIds).associateBy { it.questionId }

        val historyUpdates = answers.map { item ->
            val qId = item.question.questionId
            val prev = existingHistory[qId]
            val wasCorrect = item.isCorrect
            QuestionHistoryEntity(
                questionId = qId,
                timesSeen = (prev?.timesSeen ?: 0) + 1,
                timesCorrect = (prev?.timesCorrect ?: 0) + if (wasCorrect) 1 else 0,
                timesWrong = (prev?.timesWrong ?: 0) + if (wasCorrect) 0 else 1,
                lastWasCorrect = wasCorrect,
                lastSeenAt = completedAtMillis
            )
        }

        val sessionEntity = QuizSessionEntity(
            completedAt = completedAtMillis,
            poolMode = mode.name,
            score = grade.correctCount,
            totalQuestions = grade.totalCount,
            gradeLabel = grade.labelFr
        )

        val answerEntities = answers.map { item ->
            val q = item.question
            val selectedText = q.displayChoices.getOrNull(item.selectedDisplayIndex).orEmpty()
            val correctText = q.displayChoices.getOrNull(q.correctDisplayIndex).orEmpty()
            SessionAnswerEntity(
                sessionId = 0L,
                questionId = q.questionId,
                questionText = q.prompt,
                selectedAnswerText = selectedText,
                correctAnswerText = correctText,
                isCorrect = item.isCorrect,
                factSheetUrl = q.factSheetUrl,
                factSheetTitle = q.factSheetTitle,
                factSheetVerdict = q.factSheetVerdict,
                explanation = q.explanation
            )
        }

        historyDao.recordCompletedSession(
            session = sessionEntity,
            answers = answerEntities,
            historyUpdates = historyUpdates
        )
        return grade
    }

    suspend fun syncWithPublicSite(): SyncResult {
        ensureInitialized()
        val result = syncService.syncFromPublicSite()
        val now = System.currentTimeMillis()
        when (result) {
            is SyncResult.Success -> {
                val summary = buildString {
                    append("${result.totalRemoteSheets} fiches vérifiées")
                    if (result.updatedCount > 0) append(", ${result.updatedCount} mise(s) à jour")
                    if (result.newlyDiscoveredCount > 0) append(", ${result.newlyDiscoveredCount} nouvelle(s) fiche(s)")
                    if (result.updatedCount == 0 && result.newlyDiscoveredCount == 0) append(" — tout est à jour")
                }
                prefs.recordSyncResult(now, summary)
            }

            is SyncResult.Failure -> {
                prefs.recordSyncResult(now, result.messageFr)
            }
        }
        return result
    }

    suspend fun resetAllProgress() {
        historyDao.clearAllProgress()
    }
}
