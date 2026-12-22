package org.voixdunucleaire.faceaunucleaire.quiz.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "fact_sheets")
data class FactSheetEntity(
    @PrimaryKey val id: Int,
    val slug: String,
    val title: String,
    val verdict: String,
    val categoriesJson: String,
    val summaryShort: String,
    val detailText: String,
    val sourcesJson: String,
    val url: String,
    val modifiedAt: String
)

@Entity(
    tableName = "questions",
    foreignKeys = [
        ForeignKey(
            entity = FactSheetEntity::class,
            parentColumns = ["id"],
            childColumns = ["factSheetId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("factSheetId")]
)
data class QuestionEntity(
    @PrimaryKey val id: String,
    val factSheetId: Int,
    val question: String,
    val choicesJson: String,
    val correctIndex: Int,
    val explanation: String,
    val reviewStatus: String,
    val isActive: Boolean = true
)

@Entity(tableName = "question_history")
data class QuestionHistoryEntity(
    @PrimaryKey val questionId: String,
    val timesSeen: Int,
    val timesCorrect: Int,
    val timesWrong: Int,
    val lastWasCorrect: Boolean,
    val lastSeenAt: Long
)

@Entity(tableName = "quiz_sessions")
data class QuizSessionEntity(
    @PrimaryKey(autoGenerate = true) val sessionId: Long = 0,
    val completedAt: Long,
    val poolMode: String,
    val score: Int,
    val totalQuestions: Int,
    val gradeLabel: String
)

@Entity(
    tableName = "session_answers",
    foreignKeys = [
        ForeignKey(
            entity = QuizSessionEntity::class,
            parentColumns = ["sessionId"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("sessionId")]
)
data class SessionAnswerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val questionId: String,
    val questionText: String,
    val selectedAnswerText: String,
    val correctAnswerText: String,
    val isCorrect: Boolean,
    val factSheetUrl: String,
    val factSheetTitle: String,
    val factSheetVerdict: String,
    val explanation: String
)

data class QuizSessionWithAnswers(
    @Embedded val session: QuizSessionEntity,
    @Relation(
        parentColumn = "sessionId",
        entityColumn = "sessionId"
    )
    val answers: List<SessionAnswerEntity>
)
