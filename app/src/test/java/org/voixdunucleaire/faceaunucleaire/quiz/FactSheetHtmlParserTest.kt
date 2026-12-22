package org.voixdunucleaire.faceaunucleaire.quiz

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.voixdunucleaire.faceaunucleaire.quiz.data.sync.FactSheetHtmlParser

class FactSheetHtmlParserTest {

    private val parser = FactSheetHtmlParser()

    private fun readFixture(name: String): String =
        requireNotNull(javaClass.classLoader?.getResourceAsStream("fixtures/$name")) {
            "Missing test fixture: $name"
        }.bufferedReader(Charsets.UTF_8).use { it.readText() }

    @Test
    fun parsesRealFauxFactSheetFixture() {
        val html = readFixture("sample_fact_sheet_faux.html")
        val parsed = parser.parse(html)

        assertEquals("Faux", parsed.verdict)
        assertTrue(parsed.summaryShort.isNotBlank())
        assertTrue(parsed.detailText.isNotBlank())
        assertTrue(parsed.sources.isNotEmpty())
    }

    @Test
    fun parsesRealBiaiseFactSheetFixture() {
        val html = readFixture("sample_fact_sheet_biaise.html")
        val parsed = parser.parse(html)

        assertEquals("Biaisé", parsed.verdict)
        assertTrue(parsed.summaryShort.isNotBlank())
        assertTrue(parsed.detailText.isNotBlank())
    }

    @Test
    fun fallsBackToHtmlSectionsWhenJsonLdAbsent() {
        val html = """
            <html><body>
              <p class="text-2xl font-bold">Trompeur !</p>
              <div class="mb-12">
                <h2 class="text-2xl font-bold mb-4">En bref</h2>
                <div class="prose prose-lg">Résumé &nbsp; court sans JSON-LD.</div>
              </div>
              <div class="mb-12">
                <h2 class="text-2xl font-bold mb-4">En détail</h2>
                <div class="prose prose-lg"><p>Paragraphe 1.</p><p>Paragraphe 2.</p></div>
              </div>
              <div class="border-t pt-8">
                <h2 class="text-2xl font-bold mb-4">Sources :</h2>
                <div class="prose prose-lg references"><p>[1] <a href="https://example.org/rapport">Rapport officiel</a></p></div>
              </div>
            </body></html>
        """.trimIndent()

        val parsed = parser.parse(html)
        assertEquals("Trompeur", parsed.verdict)
        assertEquals("Résumé court sans JSON-LD.", parsed.summaryShort)
        assertTrue(parsed.detailText.contains("Paragraphe 1."))
        assertTrue(parsed.detailText.contains("Paragraphe 2."))
        assertEquals(1, parsed.sources.size)
        assertTrue(parsed.sources.first().contains("https://example.org/rapport"))
    }
}
