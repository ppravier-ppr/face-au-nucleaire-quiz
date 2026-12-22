package org.voixdunucleaire.faceaunucleaire.quiz.domain

import kotlinx.serialization.json.Json
import org.voixdunucleaire.faceaunucleaire.quiz.data.local.FactSheetEntity
import org.voixdunucleaire.faceaunucleaire.quiz.data.local.QuestionEntity
import org.voixdunucleaire.faceaunucleaire.quiz.data.local.QuestionHistoryEntity
import org.voixdunucleaire.faceaunucleaire.quiz.data.prefs.QuestionPoolMode
import kotlin.math.min
import kotlin.random.Random

class QuizBuilderUseCase(
    private val json: Json = Json { ignoreUnknownKeys = true }
) {
    fun buildQuiz(
        mode: QuestionPoolMode,
        questions: List<QuestionEntity>,
        factSheetsById: Map<Int, FactSheetEntity>,
        historyByQuestionId: Map<String, QuestionHistoryEntity>,
        quizSize: Int = DEFAULT_QUIZ_SIZE,
        random: Random = Random.Default
    ): PreparedQuiz {
        val activeQuestions = questions.filter { it.isActive && factSheetsById.containsKey(it.factSheetId) }
        if (activeQuestions.isEmpty()) {
            return PreparedQuiz(
                mode = mode,
                questions = emptyList(),
                requestedCount = quizSize,
                poolNotice = PoolNotice.NoQuestionsInCatalog
            )
        }

        val orderedCandidates: List<QuestionEntity> = when (mode) {
            QuestionPoolMode.NEW_ONLY -> {
                activeQuestions
                    .filter { q -> (historyByQuestionId[q.id]?.timesSeen ?: 0) == 0 }
                    .shuffled(random)
            }

            QuestionPoolMode.OLD_ONLY -> {
                buildOldOnlyPriorityOrder(activeQuestions, historyByQuestionId, random)
            }

            QuestionPoolMode.MIXED -> {
                buildMixedOrder(activeQuestions, historyByQuestionId, random)
            }
        }

        if (orderedCandidates.isEmpty()) {
            val notice = when (mode) {
                QuestionPoolMode.NEW_ONLY -> PoolNotice.NoNewQuestionsLeft
                QuestionPoolMode.OLD_ONLY -> PoolNotice.NoHistoryYet
                QuestionPoolMode.MIXED -> PoolNotice.NoQuestionsInCatalog
            }
            return PreparedQuiz(
                mode = mode,
                questions = emptyList(),
                requestedCount = quizSize,
                poolNotice = notice
            )
        }

        val selected = selectWithFactSheetDiversity(orderedCandidates, quizSize)

        val preparedQuestions = selected.map { entity ->
            val sheet = factSheetsById.getValue(entity.factSheetId)
            val history = historyByQuestionId[entity.id]
            val originalChoices = decodeStringList(entity.choicesJson)
            val indexedShuffled = originalChoices.mapIndexed { index, text -> index to text }.shuffled(random)
            val newCorrectIndex = indexedShuffled.indexOfFirst { it.first == entity.correctIndex }.coerceAtLeast(0)
            val categories = decodeStringList(sheet.categoriesJson)

            PreparedQuizQuestion(
                questionId = entity.id,
                factSheetId = sheet.id,
                factSheetTitle = sheet.title,
                factSheetVerdict = sheet.verdict,
                factSheetCategory = categories.firstOrNull() ?: "Nucléaire",
                factSheetSummaryShort = sheet.summaryShort,
                factSheetUrl = sheet.url,
                prompt = entity.question,
                displayChoices = indexedShuffled.map { it.second },
                correctDisplayIndex = newCorrectIndex,
                explanation = entity.explanation,
                wasPreviouslyWrong = history != null && !history.lastWasCorrect,
                timesSeenBefore = history?.timesSeen ?: 0
            )
        }

        val notice = if (preparedQuestions.size < quizSize) {
            PoolNotice.FewerThanRequested(
                availableCount = preparedQuestions.size,
                requestedCount = quizSize
            )
        } else {
            PoolNotice.None
        }

        return PreparedQuiz(
            mode = mode,
            questions = preparedQuestions,
            requestedCount = quizSize,
            poolNotice = notice
        )
    }

    private fun buildOldOnlyPriorityOrder(
        activeQuestions: List<QuestionEntity>,
        historyByQuestionId: Map<String, QuestionHistoryEntity>,
        random: Random
    ): List<QuestionEntity> {
        val seen = activeQuestions.filter { q -> (historyByQuestionId[q.id]?.timesSeen ?: 0) > 0 }
        if (seen.isEmpty()) return emptyList()

        // Tier 1: Most recently answered WRONG (highest priority), sorted by highest timesWrong
        val tier1 = seen.filter { q ->
            val h = historyByQuestionId.getValue(q.id)
            !h.lastWasCorrect
        }.shuffled(random).sortedByDescending { q ->
            historyByQuestionId.getValue(q.id).timesWrong
        }

        // Tier 2: Recovered after at least one past error (medium priority)
        val tier2 = seen.filter { q ->
            val h = historyByQuestionId.getValue(q.id)
            h.lastWasCorrect && h.timesWrong > 0
        }.shuffled(random).sortedWith(
            compareByDescending<QuestionEntity> { historyByQuestionId.getValue(it.id).timesWrong }
                .thenBy { historyByQuestionId.getValue(it.id).lastSeenAt }
        )

        // Tier 3: Never missed yet (lowest priority), oldest seen first
        val tier3 = seen.filter { q ->
            val h = historyByQuestionId.getValue(q.id)
            h.lastWasCorrect && h.timesWrong == 0
        }.shuffled(random).sortedBy { q ->
            historyByQuestionId.getValue(q.id).lastSeenAt
        }

        return tier1 + tier2 + tier3
    }

    private fun buildMixedOrder(
        activeQuestions: List<QuestionEntity>,
        historyByQuestionId: Map<String, QuestionHistoryEntity>,
        random: Random
    ): List<QuestionEntity> {
        // Surface up to 3 currently wrong questions from distinct fact sheets, then fill randomly from full pool
        val currentlyWrong = activeQuestions
            .filter { q ->
                val h = historyByQuestionId[q.id]
                h != null && h.timesSeen > 0 && !h.lastWasCorrect
            }
            .shuffled(random)
            .sortedByDescending { historyByQuestionId.getValue(it.id).timesWrong }

        val priorityPrefix = selectWithFactSheetDiversity(
            currentlyWrong,
            min(MIXED_PRIORITY_MISSED_CAP, currentlyWrong.size)
        )
        val prefixIds = priorityPrefix.mapTo(HashSet()) { it.id }
        val rest = activeQuestions.filterNot { it.id in prefixIds }.shuffled(random)
        return priorityPrefix + rest
    }

    private fun selectWithFactSheetDiversity(
        orderedCandidates: List<QuestionEntity>,
        limit: Int
    ): List<QuestionEntity> {
        if (limit <= 0 || orderedCandidates.isEmpty()) return emptyList()
        val selected = mutableListOf<QuestionEntity>()
        val selectedIds = HashSet<String>()
        val usedSheetIds = HashSet<Int>()

        // Pass 1: maximum 1 question per fact sheet
        for (candidate in orderedCandidates) {
            if (selected.size >= limit) break
            if (candidate.factSheetId !in usedSheetIds) {
                selected.add(candidate)
                selectedIds.add(candidate.id)
                usedSheetIds.add(candidate.factSheetId)
            }
        }

        // Pass 2: if fewer than `limit` distinct fact sheets were eligible, allow a 2nd question from same sheet
        if (selected.size < limit) {
            for (candidate in orderedCandidates) {
                if (selected.size >= limit) break
                if (candidate.id !in selectedIds) {
                    selected.add(candidate)
                    selectedIds.add(candidate.id)
                }
            }
        }

        return selected
    }

    private fun decodeStringList(rawJson: String): List<String> =
        runCatching { json.decodeFromString<List<String>>(rawJson) }.getOrDefault(emptyList())

    companion object {
        const val DEFAULT_QUIZ_SIZE = 10
        const val MIXED_PRIORITY_MISSED_CAP = 3
    }
}
