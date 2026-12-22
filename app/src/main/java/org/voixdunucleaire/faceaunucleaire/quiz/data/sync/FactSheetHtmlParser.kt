package org.voixdunucleaire.faceaunucleaire.quiz.data.sync

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.jsoup.Jsoup
import org.jsoup.nodes.Element

data class ParsedFactSheetContent(
    val verdict: String,
    val summaryShort: String,
    val detailText: String,
    val sources: List<String>
)

class FactSheetHtmlParser(
    private val json: Json = Json { ignoreUnknownKeys = true }
) {
    fun parse(html: String): ParsedFactSheetContent {
        val doc = Jsoup.parse(html)

        var verdict = ""
        var summaryShort = ""

        val ldScripts = doc.select("script[type=application/ld+json]")
        for (script in ldScripts) {
            val raw = script.data().trim()
            if (!raw.contains("ClaimReview")) continue
            val claimReview = findClaimReviewObject(raw) ?: continue
            val rating = claimReview["reviewRating"]?.jsonObject
            val altName = rating?.get("alternateName")?.jsonPrimitive?.content.orEmpty()
            if (altName.isNotBlank()) {
                verdict = normalizeVerdict(altName)
            }
            val itemReviewed = claimReview["itemReviewed"]?.jsonObject
            val desc = itemReviewed?.get("description")?.jsonPrimitive?.content.orEmpty()
            if (desc.isNotBlank()) {
                summaryShort = cleanInlineText(desc)
            }
            if (verdict.isNotBlank() && summaryShort.isNotBlank()) break
        }

        if (verdict.isBlank()) {
            val heroVerdict = doc.selectFirst("p.text-2xl.font-bold")?.text().orEmpty()
            if (heroVerdict.isNotBlank()) {
                verdict = normalizeVerdict(heroVerdict)
            }
        }

        if (summaryShort.isBlank()) {
            val enBrefDiv = findProseDivAfterHeading(doc.select("h2"), "En bref")
            if (enBrefDiv != null) {
                summaryShort = extractParagraphText(enBrefDiv)
            }
        }

        val enDetailDiv = findProseDivAfterHeading(doc.select("h2"), "En détail")
        val detailText = if (enDetailDiv != null) {
            extractParagraphText(enDetailDiv)
        } else {
            ""
        }

        val sourcesDiv = findProseDivAfterHeading(doc.select("h2"), "Sources")
        val sources = if (sourcesDiv != null) {
            extractSourcesList(sourcesDiv)
        } else {
            emptyList()
        }

        return ParsedFactSheetContent(
            verdict = verdict,
            summaryShort = summaryShort,
            detailText = detailText,
            sources = sources
        )
    }

    private fun findClaimReviewObject(rawJson: String): JsonObject? {
        val element: JsonElement = runCatching { json.parseToJsonElement(rawJson) }.getOrNull() ?: return null
        return when (element) {
            is JsonObject -> {
                if (element["@type"]?.jsonPrimitive?.content == "ClaimReview") {
                    element
                } else {
                    element["@graph"]?.jsonArray?.firstOrNull { node ->
                        node is JsonObject && node["@type"]?.jsonPrimitive?.content == "ClaimReview"
                    }?.jsonObject
                }
            }
            is JsonArray -> element.firstOrNull { node ->
                node is JsonObject && node["@type"]?.jsonPrimitive?.content == "ClaimReview"
            }?.jsonObject
            else -> null
        }
    }

    private fun findProseDivAfterHeading(headings: List<Element>, prefix: String): Element? {
        val target = prefix.lowercase()
        for (h2 in headings) {
            val text = cleanInlineText(h2.text()).lowercase()
            if (text.startsWith(target)) {
                var sibling = h2.nextElementSibling()
                while (sibling != null) {
                    if (sibling.tagName().equals("div", ignoreCase = true) && sibling.hasClass("prose")) {
                        return sibling
                    }
                    sibling = sibling.nextElementSibling()
                }
            }
        }
        return null
    }

    private fun extractParagraphText(container: Element): String {
        val blocks = container.select("p, h2, h3, h4, li, blockquote, figcaption")
        if (blocks.isEmpty()) {
            return cleanInlineText(container.text())
        }
        val lines = mutableListOf<String>()
        for (el in blocks) {
            val raw = cleanInlineText(el.text())
            if (raw.isNotBlank()) {
                val formatted = if (el.tagName().equals("li", ignoreCase = true)) "- $raw" else raw
                if (lines.lastOrNull() != formatted) {
                    lines.add(formatted)
                }
            }
        }
        return lines.joinToString("\n\n")
    }

    private fun extractSourcesList(container: Element): List<String> {
        val blocks = container.select("p, li")
        val targetBlocks = if (blocks.isEmpty()) listOf(container) else blocks
        return targetBlocks.mapNotNull { block ->
            val clone = block.clone()
            for (link in clone.select("a[href]")) {
                val href = link.attr("href").trim()
                val label = cleanInlineText(link.text())
                if (href.startsWith("http") && !label.contains(href)) {
                    link.text(if (label.isBlank()) href else "$label ($href)")
                }
            }
            val cleaned = cleanInlineText(clone.text())
            if (cleaned.isBlank() || cleaned.matches(Regex("[\\[\\]\\d\\s.]+"))) null else cleaned
        }
    }

    internal fun normalizeVerdict(raw: String): String {
        val stripped = cleanInlineText(raw).trimEnd('!', ' ').trim()
        return when (stripped.lowercase()) {
            "faux" -> "Faux"
            "vrai" -> "Vrai"
            "biaisé", "biaise" -> "Biaisé"
            "trompeur" -> "Trompeur"
            "incomplet" -> "Incomplet"
            "nuancé" -> "Nuancé"
            "plutôt faux" -> "Plutôt faux"
            "plutôt vrai" -> "Plutôt vrai"
            else -> stripped
        }
    }

    internal fun cleanInlineText(raw: String): String =
        raw.replace('\u00A0', ' ')
            .replace('\u2009', ' ')
            .replace('\u202F', ' ')
            .replace("\u200B", "")
            .replace(Regex("\\s+"), " ")
            .trim()
}
