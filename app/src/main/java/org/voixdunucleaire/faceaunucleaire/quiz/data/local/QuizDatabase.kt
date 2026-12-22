package org.voixdunucleaire.faceaunucleaire.quiz.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        FactSheetEntity::class,
        QuestionEntity::class,
        QuestionHistoryEntity::class,
        QuizSessionEntity::class,
        SessionAnswerEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class QuizDatabase : RoomDatabase() {
    abstract fun catalogDao(): CatalogDao
    abstract fun historyDao(): HistoryDao

    companion object {
        fun build(context: Context): QuizDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                QuizDatabase::class.java,
                "face_au_nucleaire_quiz.db"
            ).build()
    }
}
