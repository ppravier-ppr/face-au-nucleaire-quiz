package org.voixdunucleaire.faceaunucleaire.quiz

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.voixdunucleaire.faceaunucleaire.quiz.data.local.FactSheetEntity
import org.voixdunucleaire.faceaunucleaire.quiz.data.local.QuestionEntity
import org.voixdunucleaire.faceaunucleaire.quiz.data.local.QuestionHistoryEntity
import org.voixdunucleaire.faceaunucleaire.quiz.data.local.QuizDatabase
import org.voixdunucleaire.faceaunucleaire.quiz.data.local.QuizSessionEntity
import org.voixdunucleaire.faceaunucleaire.quiz.data.local.SessionAnswerEntity
import org.voixdunucleaire.faceaunucleaire.quiz.data.prefs.QuestionPoolMode
import org.voixdunucleaire.faceaunucleaire.quiz.domain.QuizBuilderUseCase
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
class QuizDatabaseTest {

    private lateinit var db: QuizDatabase

    @Before
    fun setup() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            QuizDatabase::class.java
        ).allowMainThreadQueries().build()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun atomicSessionRecordingCatalogUpsertAndResetBehavior() = runTest {
        val catalogDao = db.catalogDao()
        val historyDao = db.historyDao()

        val sheets = (1..3).map { id ->
            FactSheetEntity(
                id = id,
                slug = "slug-$id",
                title = "Fiche $id",
                verdict = "Faux",
                categoriesJson = """["Climat"]""",
                summaryShort = "Résumé $id",
                detailText = "Détail $id",
                sourcesJson = "[]",
                url = "https://faceaunucleaire.fr/idee-recue/slug-$id/",
                modifiedAt = "2026-12-01"
            )
        }
        val questions = (1..3).map { id ->
            QuestionEntity(
                id = "q${id}_1",
                factSheetId = id,
                question = "Question $id ?",
                choicesJson = """["A","B","C","D"]""",
                correctIndex = 0,
                explanation = "Explication $id",
                reviewStatus = "draft_ai",
                isActive = true
            )
        }

        catalogDao.upsertFactSheets(sheets)
        catalogDao.upsertQuestions(questions)

        val session = QuizSessionEntity(
            completedAt = 1_700_000_000_000L,
            poolMode = QuestionPoolMode.NEW_ONLY.name,
            score = 2,
            totalQuestions = 3,
            gradeLabel = "Bon niveau"
        )
        val answers = listOf(
            SessionAnswerEntity(0, 0, "q1_1", "Question 1 ?", "A", "A", true, sheets[0].url, sheets[0].title, "Faux", "Explication 1"),
            SessionAnswerEntity(0, 0, "q2_1", "Question 2 ?", "B", "A", false, sheets[1].url, sheets[1].title, "Faux", "Explication 2"),
            SessionAnswerEntity(0, 0, "q3_1", "Question 3 ?", "A", "A", true, sheets[2].url, sheets[2].title, "Faux", "Explication 3")
        )
        val histories = listOf(
            QuestionHistoryEntity("q1_1", timesSeen = 1, timesCorrect = 1, timesWrong = 0, lastWasCorrect = true, lastSeenAt = 10L),
            QuestionHistoryEntity("q2_1", timesSeen = 1, timesCorrect = 0, timesWrong = 1, lastWasCorrect = false, lastSeenAt = 10L),
            QuestionHistoryEntity("q3_1", timesSeen = 1, timesCorrect = 1, timesWrong = 0, lastWasCorrect = true, lastSeenAt = 10L)
        )

        historyDao.recordCompletedSession(session, answers, histories)

        val sessions = historyDao.observeSessionsWithAnswers().first()
        assertEquals(1, sessions.size)
        assertEquals(3, sessions[0].answers.size)

        // Verify OLD_ONLY prioritizes q2_1 (the missed question) first
        val builder = QuizBuilderUseCase()
        val oldQuiz = builder.buildQuiz(
            mode = QuestionPoolMode.OLD_ONLY,
            questions = catalogDao.getActiveQuestions(),
            factSheetsById = catalogDao.getAllFactSheets().associateBy { it.id },
            historyByQuestionId = historyDao.getAllHistory().associateBy { it.questionId },
            quizSize = 3,
            random = Random(1)
        )
        assertEquals("q2_1", oldQuiz.questions.first().questionId)
        assertTrue(oldQuiz.questions.first().wasPreviouslyWrong)

        // Verify @Upsert on fact sheets & questions preserves user history and sessions!
        catalogDao.upsertFactSheets(listOf(sheets[0].copy(title = "Fiche 1 mise à jour")))
        assertEquals(1, historyDao.observeSessionsWithAnswers().first().size)
        assertEquals(3, historyDao.getAllHistory().size)
        assertEquals(3, catalogDao.countActiveQuestions())

        // Verify clearAllProgress deletes history & sessions while keeping catalog intact
        historyDao.clearAllProgress()
        assertTrue(historyDao.observeSessionsWithAnswers().first().isEmpty())
        assertTrue(historyDao.getAllHistory().isEmpty())
        assertEquals(3, catalogDao.countFactSheets())
        assertEquals(3, catalogDao.countActiveQuestions())
        assertFalse(catalogDao.getAllFactSheets().isEmpty())
    }
}
