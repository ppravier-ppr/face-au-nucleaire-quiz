package org.voixdunucleaire.faceaunucleaire.quiz.data.catalog

import android.content.Context
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.voixdunucleaire.faceaunucleaire.quiz.data.local.FactSheetEntity
import org.voixdunucleaire.faceaunucleaire.quiz.data.local.QuestionEntity
import org.voixdunucleaire.faceaunucleaire.quiz.data.local.QuizDatabase
import org.voixdunucleaire.faceaunucleaire.quiz.data.prefs.UserPreferencesRepository

class CatalogSeeder(
    private val context: Context,
    private val database: QuizDatabase,
    private val prefs: UserPreferencesRepository,
    private val json: Json = Json { ignoreUnknownKeys = true }
) {
    private val mutex = Mutex()

    suspend fun ensureSeeded(): String = mutex.withLock {
        val catalogDao = database.catalogDao()
        val currentPrefs = prefs.currentPreferences()
        val sheetCount = catalogDao.countFactSheets()
        val questionCount = catalogDao.countActiveQuestions()

        val rawJson = withContext(Dispatchers.IO) {
            context.assets.open("quiz_catalog.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        }
        val catalog = json.decodeFromString<CatalogFileDto>(rawJson)

        val needsSeed = sheetCount == 0 ||
            questionCount == 0 ||
            currentPrefs.seededCatalogVersion != catalog.catalogVersion

        if (needsSeed) {
            val factSheetEntities = catalog.factSheets.map { sheet ->
                FactSheetEntity(
                    id = sheet.id,
                    slug = sheet.slug,
                    title = sheet.title,
                    verdict = sheet.verdict,
                    categoriesJson = json.encodeToString(sheet.categories),
                    summaryShort = sheet.summaryShort,
                    detailText = sheet.detailText,
                    sourcesJson = json.encodeToString(sheet.sources),
                    url = sheet.url,
                    modifiedAt = sheet.modifiedAt
                )
            }
            val questionEntities = catalog.questions.map { q ->
                QuestionEntity(
                    id = q.id,
                    factSheetId = q.factSheetId,
                    question = q.question,
                    choicesJson = json.encodeToString(q.choices),
                    correctIndex = q.correctIndex,
                    explanation = q.explanation,
                    reviewStatus = q.reviewStatus,
                    isActive = true
                )
            }
            // Upsert inside a transaction so user history & past quiz sessions are preserved.
            database.withTransaction {
                catalogDao.upsertFactSheets(factSheetEntities)
                catalogDao.upsertQuestions(questionEntities)
            }
            prefs.setSeededCatalogVersion(catalog.catalogVersion)
        }
        return catalog.catalogVersion
    }
}
