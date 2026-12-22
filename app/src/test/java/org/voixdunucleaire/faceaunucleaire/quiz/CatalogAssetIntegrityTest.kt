package org.voixdunucleaire.faceaunucleaire.quiz

import androidx.test.core.app.ApplicationProvider
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.voixdunucleaire.faceaunucleaire.quiz.data.catalog.CatalogFileDto
import java.io.File

@RunWith(RobolectricTestRunner::class)
class CatalogAssetIntegrityTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun bundledCatalogJsonMeetsAllIntegrityInvariants() {
        val raw = runCatching {
            val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
            ctx.assets.open("quiz_catalog.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrElse {
            File("src/main/assets/quiz_catalog.json").readText(Charsets.UTF_8)
        }

        val catalog = json.decodeFromString<CatalogFileDto>(raw)
        assertEquals(1, catalog.schemaVersion)
        assertEquals(103, catalog.factSheets.size)
        assertEquals(206, catalog.questions.size)

        val sheetIds = catalog.factSheets.map { it.id }.toSet()
        assertEquals(103, sheetIds.size)

        for (sheet in catalog.factSheets) {
            assertTrue("Empty title on ${sheet.id}", sheet.title.isNotBlank())
            assertTrue("Empty verdict on ${sheet.id}", sheet.verdict.isNotBlank())
            assertTrue("Empty summary on ${sheet.id}", sheet.summaryShort.isNotBlank())
            assertTrue("Empty detail on ${sheet.id}", sheet.detailText.isNotBlank())
            assertTrue("Invalid url on ${sheet.id}", sheet.url.startsWith("https://faceaunucleaire.fr/"))
        }

        val htmlTagRegex = Regex("<[a-zA-Z/][^>]*>")
        val htmlEntityRegex = Regex("&(?:#\\d+|#x[0-9a-fA-F]+|[a-zA-Z]{2,8});")
        val questionIds = HashSet<String>()

        for (q in catalog.questions) {
            assertTrue("Duplicate qId ${q.id}", questionIds.add(q.id))
            assertTrue("Missing factSheetId ${q.factSheetId}", q.factSheetId in sheetIds)
            assertEquals("Expected 4 choices on ${q.id}", 4, q.choices.size)
            assertEquals("Duplicate choices on ${q.id}", 4, q.choices.map { it.trim().lowercase() }.toSet().size)
            assertTrue("Invalid correctIndex on ${q.id}", q.correctIndex in 0..3)
            assertTrue("Empty explanation on ${q.id}", q.explanation.isNotBlank())

            val allText = listOf(q.question, q.explanation) + q.choices
            for (t in allText) {
                assertFalse("HTML tag in ${q.id}: $t", htmlTagRegex.containsMatchIn(t))
                assertFalse("HTML entity in ${q.id}: $t", htmlEntityRegex.containsMatchIn(t))
            }
        }
    }
}
