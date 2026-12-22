package org.voixdunucleaire.faceaunucleaire.quiz.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CatalogDao {
    @Upsert
    suspend fun upsertFactSheets(factSheets: List<FactSheetEntity>)

    @Upsert
    suspend fun upsertQuestions(questions: List<QuestionEntity>)

    @Query("SELECT * FROM fact_sheets")
    suspend fun getAllFactSheets(): List<FactSheetEntity>

    @Query("SELECT * FROM fact_sheets")
    fun observeAllFactSheets(): Flow<List<FactSheetEntity>>

    @Query("SELECT * FROM fact_sheets WHERE id = :id LIMIT 1")
    suspend fun getFactSheetById(id: Int): FactSheetEntity?

    @Query("SELECT * FROM questions WHERE isActive = 1")
    suspend fun getActiveQuestions(): List<QuestionEntity>

    @Query("SELECT * FROM questions WHERE isActive = 1")
    fun observeActiveQuestions(): Flow<List<QuestionEntity>>

    @Query("SELECT COUNT(*) FROM fact_sheets")
    suspend fun countFactSheets(): Int

    @Query("SELECT COUNT(*) FROM questions WHERE isActive = 1")
    suspend fun countActiveQuestions(): Int

    @Query("SELECT COUNT(*) FROM fact_sheets")
    fun observeFactSheetCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM questions WHERE isActive = 1")
    fun observeActiveQuestionCount(): Flow<Int>
}

@Dao
interface HistoryDao {
    @Query("SELECT * FROM question_history")
    fun observeAllHistory(): Flow<List<QuestionHistoryEntity>>

    @Query("SELECT * FROM question_history")
    suspend fun getAllHistory(): List<QuestionHistoryEntity>

    @Query("SELECT * FROM question_history WHERE questionId IN (:questionIds)")
    suspend fun getHistoryForIds(questionIds: List<String>): List<QuestionHistoryEntity>

    @Transaction
    @Query("SELECT * FROM quiz_sessions ORDER BY completedAt DESC")
    fun observeSessionsWithAnswers(): Flow<List<QuizSessionWithAnswers>>

    @Insert
    suspend fun insertSession(session: QuizSessionEntity): Long

    @Insert
    suspend fun insertSessionAnswers(answers: List<SessionAnswerEntity>)

    @Upsert
    suspend fun upsertQuestionHistories(histories: List<QuestionHistoryEntity>)

    @Query("DELETE FROM session_answers")
    suspend fun deleteAllSessionAnswers()

    @Query("DELETE FROM quiz_sessions")
    suspend fun deleteAllSessions()

    @Query("DELETE FROM question_history")
    suspend fun deleteAllQuestionHistory()

    @Transaction
    suspend fun recordCompletedSession(
        session: QuizSessionEntity,
        answers: List<SessionAnswerEntity>,
        historyUpdates: List<QuestionHistoryEntity>
    ): Long {
        val insertedSessionId = insertSession(session)
        val linkedAnswers = answers.map { it.copy(sessionId = insertedSessionId) }
        insertSessionAnswers(linkedAnswers)
        upsertQuestionHistories(historyUpdates)
        return insertedSessionId
    }

    @Transaction
    suspend fun clearAllProgress() {
        deleteAllSessionAnswers()
        deleteAllSessions()
        deleteAllQuestionHistory()
    }
}
