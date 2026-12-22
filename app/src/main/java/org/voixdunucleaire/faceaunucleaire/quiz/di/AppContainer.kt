package org.voixdunucleaire.faceaunucleaire.quiz.di

import android.content.Context
import kotlinx.serialization.json.Json
import org.voixdunucleaire.faceaunucleaire.quiz.data.QuizRepository
import org.voixdunucleaire.faceaunucleaire.quiz.data.catalog.CatalogSeeder
import org.voixdunucleaire.faceaunucleaire.quiz.data.local.QuizDatabase
import org.voixdunucleaire.faceaunucleaire.quiz.data.prefs.UserPreferencesRepository
import org.voixdunucleaire.faceaunucleaire.quiz.data.sync.FaceAuNucleaireSyncService
import org.voixdunucleaire.faceaunucleaire.quiz.data.sync.FactSheetHtmlParser
import org.voixdunucleaire.faceaunucleaire.quiz.domain.GradingUseCase
import org.voixdunucleaire.faceaunucleaire.quiz.domain.QuizBuilderUseCase

class AppContainer(context: Context) {
    private val json = Json { ignoreUnknownKeys = true }
    val database: QuizDatabase = QuizDatabase.build(context)
    val preferencesRepository: UserPreferencesRepository = UserPreferencesRepository(context)
    private val seeder = CatalogSeeder(
        context = context,
        database = database,
        prefs = preferencesRepository,
        json = json
    )
    private val syncService = FaceAuNucleaireSyncService(
        catalogDao = database.catalogDao(),
        parser = FactSheetHtmlParser(json = json),
        json = json
    )
    val quizRepository: QuizRepository = QuizRepository(
        catalogDao = database.catalogDao(),
        historyDao = database.historyDao(),
        seeder = seeder,
        prefs = preferencesRepository,
        syncService = syncService,
        quizBuilder = QuizBuilderUseCase(json = json),
        gradingUseCase = GradingUseCase()
    )
}
