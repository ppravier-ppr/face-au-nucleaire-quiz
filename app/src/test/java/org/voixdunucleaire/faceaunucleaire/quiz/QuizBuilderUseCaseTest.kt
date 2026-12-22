package org.voixdunucleaire.faceaunucleaire.quiz

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.voixdunucleaire.faceaunucleaire.quiz.data.local.FactSheetEntity
import org.voixdunucleaire.faceaunucleaire.quiz.data.local.QuestionEntity
import org.voixdunucleaire.faceaunucleaire.quiz.data.local.QuestionHistoryEntity
import org.voixdunucleaire.faceaunucleaire.quiz.data.prefs.QuestionPoolMode
import org.voixdunucleaire.faceaunucleaire.quiz.domain.PoolNotice
import org.voixdunucleaire.faceaunucleaire.quiz.domain.QuizBuilderUseCase
import kotlin.random.Random

class QuizBuilderUseCaseTest {

    private val builder = QuizBuilderUseCase()

    private fun makeFixtures(sheetCount: Int = 15): Pair<Map<Int, FactSheetEntity>, List<QuestionEntity>> {
        val sheets = (1..sheetCount).associate { id ->
            id to FactSheetEntity(
                id = id,
                slug = "slug-$id",
                title = "Affirmation $id",
                verdict = "Faux",
                categoriesJson = """["Climat"]""",
                summaryShort = "Résumé $id",
                detailText = "Détail $id",
                sourcesJson = """["Source $id"]""",
                url = "https://faceaunucleaire.fr/idee-recue/slug-$id/",
                modifiedAt = "2026-12-01T00:00:00"
            )
        }
        val questions = (1..sheetCount).flatMap { sId ->
            listOf(1, 2).map { qNum ->
                QuestionEntity(
                    id = "q${sId}_$qNum",
                    factSheetId = sId,
                    question = "Question $sId.$qNum",
                    choicesJson = """["Choix A","Choix B","Choix C","Choix D"]""",
                    correctIndex = 2,
                    explanation = "Explication $sId.$qNum",
                    reviewStatus = "draft_ai",
                    isActive = true
                )
            }
        }
        return sheets to questions
    }

    @Test
    fun newOnlySelectsUnseenQuestionsWithFactSheetDiversity() {
        val (sheets, questions) = makeFixtures(15)
        val history = mapOf(
            "q1_1" to QuestionHistoryEntity("q1_1", timesSeen = 1, timesCorrect = 1, timesWrong = 0, lastWasCorrect = true, lastSeenAt = 100L),
            "q2_1" to QuestionHistoryEntity("q2_1", timesSeen = 1, timesCorrect = 0, timesWrong = 1, lastWasCorrect = false, lastSeenAt = 200L)
        )

        val quiz = builder.buildQuiz(
            mode = QuestionPoolMode.NEW_ONLY,
            questions = questions,
            factSheetsById = sheets,
            historyByQuestionId = history,
            quizSize = 10,
            random = Random(42)
        )

        assertEquals(10, quiz.questions.size)
        assertEquals(PoolNotice.None, quiz.poolNotice)
        assertTrue(quiz.questions.none { it.questionId in history.keys })
        assertEquals(10, quiz.questions.map { it.factSheetId }.toSet().size)
    }

    @Test
    fun newOnlyReturnsEmptyNoticeWhenAllSeen() {
        val (sheets, questions) = makeFixtures(3)
        val history = questions.associate {
            it.id to QuestionHistoryEntity(it.id, timesSeen = 1, timesCorrect = 1, timesWrong = 0, lastWasCorrect = true, lastSeenAt = 100L)
        }

        val quiz = builder.buildQuiz(
            mode = QuestionPoolMode.NEW_ONLY,
            questions = questions,
            factSheetsById = sheets,
            historyByQuestionId = history,
            quizSize = 10
        )

        assertTrue(quiz.questions.isEmpty())
        assertEquals(PoolNotice.NoNewQuestionsLeft, quiz.poolNotice)
    }

    @Test
    fun oldOnlyReturnsNoHistoryNoticeWhenNoneSeen() {
        val (sheets, questions) = makeFixtures(5)

        val quiz = builder.buildQuiz(
            mode = QuestionPoolMode.OLD_ONLY,
            questions = questions,
            factSheetsById = sheets,
            historyByQuestionId = emptyMap(),
            quizSize = 10
        )

        assertTrue(quiz.questions.isEmpty())
        assertEquals(PoolNotice.NoHistoryYet, quiz.poolNotice)
    }

    @Test
    fun oldOnlyStrictlyPrioritizesCurrentlyWrongThenPastWrongThenMastered() {
        val (sheets, questions) = makeFixtures(15)
        val history = mapOf(
            // Tier 3 (never wrong) - 6 questions
            "q1_1" to QuestionHistoryEntity("q1_1", timesSeen = 2, timesCorrect = 2, timesWrong = 0, lastWasCorrect = true, lastSeenAt = 500L),
            "q2_1" to QuestionHistoryEntity("q2_1", timesSeen = 1, timesCorrect = 1, timesWrong = 0, lastWasCorrect = true, lastSeenAt = 400L),
            "q3_1" to QuestionHistoryEntity("q3_1", timesSeen = 1, timesCorrect = 1, timesWrong = 0, lastWasCorrect = true, lastSeenAt = 300L),
            "q4_1" to QuestionHistoryEntity("q4_1", timesSeen = 1, timesCorrect = 1, timesWrong = 0, lastWasCorrect = true, lastSeenAt = 200L),
            "q5_1" to QuestionHistoryEntity("q5_1", timesSeen = 1, timesCorrect = 1, timesWrong = 0, lastWasCorrect = true, lastSeenAt = 100L),
            "q6_1" to QuestionHistoryEntity("q6_1", timesSeen = 1, timesCorrect = 1, timesWrong = 0, lastWasCorrect = true, lastSeenAt = 50L),
            // Tier 2 (recovered after past error) - 3 questions
            "q7_1" to QuestionHistoryEntity("q7_1", timesSeen = 2, timesCorrect = 1, timesWrong = 1, lastWasCorrect = true, lastSeenAt = 600L),
            "q8_1" to QuestionHistoryEntity("q8_1", timesSeen = 3, timesCorrect = 1, timesWrong = 2, lastWasCorrect = true, lastSeenAt = 700L),
            "q9_1" to QuestionHistoryEntity("q9_1", timesSeen = 2, timesCorrect = 1, timesWrong = 1, lastWasCorrect = true, lastSeenAt = 800L),
            // Tier 1 (currently wrong) - 4 questions
            "q10_1" to QuestionHistoryEntity("q10_1", timesSeen = 1, timesCorrect = 0, timesWrong = 1, lastWasCorrect = false, lastSeenAt = 900L),
            "q11_1" to QuestionHistoryEntity("q11_1", timesSeen = 3, timesCorrect = 0, timesWrong = 3, lastWasCorrect = false, lastSeenAt = 950L),
            "q12_1" to QuestionHistoryEntity("q12_1", timesSeen = 2, timesCorrect = 0, timesWrong = 2, lastWasCorrect = false, lastSeenAt = 960L),
            "q13_1" to QuestionHistoryEntity("q13_1", timesSeen = 1, timesCorrect = 0, timesWrong = 1, lastWasCorrect = false, lastSeenAt = 970L)
        )

        val quiz = builder.buildQuiz(
            mode = QuestionPoolMode.OLD_ONLY,
            questions = questions,
            factSheetsById = sheets,
            historyByQuestionId = history,
            quizSize = 10,
            random = Random(7)
        )

        assertEquals(10, quiz.questions.size)
        val pickedIds = quiz.questions.map { it.questionId }
        // First 4 MUST be Tier 1, ordered with q11_1 (timesWrong=3) first, then q12_1 (timesWrong=2)
        assertEquals("q11_1", pickedIds[0])
        assertEquals("q12_1", pickedIds[1])
        assertTrue(pickedIds.subList(0, 4).toSet() == setOf("q10_1", "q11_1", "q12_1", "q13_1"))
        assertTrue(quiz.questions.subList(0, 4).all { it.wasPreviouslyWrong })

        // Next 3 MUST be Tier 2, starting with q8_1 (timesWrong=2)
        assertEquals("q8_1", pickedIds[4])
        assertTrue(pickedIds.subList(4, 7).toSet() == setOf("q7_1", "q8_1", "q9_1"))
        assertFalse(quiz.questions[4].wasPreviouslyWrong)

        // Remaining 3 come from Tier 3 (oldest lastSeenAt first: 50, 100, 200 -> q6_1, q5_1, q4_1)
        assertEquals(setOf("q6_1", "q5_1", "q4_1"), pickedIds.subList(7, 10).toSet())
    }

    @Test
    fun fewerThanTenQuestionsEmitsNoticeAndBackfillsFromSameSheetWhenNeeded() {
        val (sheets, questions) = makeFixtures(3) // 3 sheets x 2 questions = 6 total questions

        val quiz = builder.buildQuiz(
            mode = QuestionPoolMode.MIXED,
            questions = questions,
            factSheetsById = sheets,
            historyByQuestionId = emptyMap(),
            quizSize = 10,
            random = Random(12)
        )

        assertEquals(6, quiz.questions.size)
        assertEquals(PoolNotice.FewerThanRequested(availableCount = 6, requestedCount = 10), quiz.poolNotice)
    }

    @Test
    fun shuffledChoicesPreserveCorrectAnswerText() {
        val (sheets, questions) = makeFixtures(12)
        val quiz = builder.buildQuiz(
            mode = QuestionPoolMode.NEW_ONLY,
            questions = questions,
            factSheetsById = sheets,
            historyByQuestionId = emptyMap(),
            quizSize = 10,
            random = Random(99)
        )

        for (q in quiz.questions) {
            assertEquals(4, q.displayChoices.size)
            assertEquals("Choix C", q.displayChoices[q.correctDisplayIndex])
        }
    }
}
