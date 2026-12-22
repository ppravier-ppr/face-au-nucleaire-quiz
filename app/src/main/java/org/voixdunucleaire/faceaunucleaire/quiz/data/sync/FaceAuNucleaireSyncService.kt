package org.voixdunucleaire.faceaunucleaire.quiz.data.sync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import org.voixdunucleaire.faceaunucleaire.quiz.data.local.CatalogDao
import org.voixdunucleaire.faceaunucleaire.quiz.data.local.FactSheetEntity
import java.io.IOException
import java.util.concurrent.TimeUnit

sealed interface SyncResult {
    data class Success(
        val totalRemoteSheets: Int,
        val updatedCount: Int,
        val newlyDiscoveredCount: Int
    ) : SyncResult

    data class Failure(val messageFr: String) : SyncResult
}

@Serializable
private data class WpCategoryDto(
    val id: Int,
    val name: String
)

@Serializable
private data class WpRenderedText(
    val rendered: String
)

@Serializable
private data class WpFactSheetDto(
    val id: Int,
    val slug: String,
    val link: String,
    val title: WpRenderedText,
    val content: WpRenderedText,
    val categorie: List<Int> = emptyList(),
    @SerialName("modified_gmt") val modifiedGmt: String = ""
)

class FaceAuNucleaireSyncService(
    private val catalogDao: CatalogDao,
    private val parser: FactSheetHtmlParser = FactSheetHtmlParser(),
    private val json: Json = Json { ignoreUnknownKeys = true },
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()
) {
    suspend fun syncFromPublicSite(): SyncResult = withContext(Dispatchers.IO) {
        try {
            val categoriesJson = fetchString("$API_BASE/categorie?per_page=100")
            val categoryMap = json.decodeFromString<List<WpCategoryDto>>(categoriesJson)
                .associate { it.id to parser.cleanInlineText(Jsoup.parse(it.name).text()) }

            val remotePosts = mutableListOf<WpFactSheetDto>()
            val (firstPageJson, totalPages) = fetchPageWithTotalPages("$API_BASE/idee-recue?per_page=100&page=1")
            remotePosts.addAll(json.decodeFromString<List<WpFactSheetDto>>(firstPageJson))
            for (page in 2..totalPages) {
                val pageJson = fetchString("$API_BASE/idee-recue?per_page=100&page=$page")
                remotePosts.addAll(json.decodeFromString<List<WpFactSheetDto>>(pageJson))
            }

            val existingById = catalogDao.getAllFactSheets().associateBy { it.id }
            val toUpsert = mutableListOf<FactSheetEntity>()
            var newlyDiscoveredCount = 0
            var updatedCount = 0

            for (post in remotePosts) {
                val existing = existingById[post.id]
                val needsFetch = existing == null || existing.modifiedAt != post.modifiedGmt
                if (!needsFetch) continue

                val html = fetchString(post.link)
                val parsed = parser.parse(html)
                val cleanTitle = parser.cleanInlineText(Jsoup.parse(post.title.rendered).text())
                val categoryNames = post.categorie.mapNotNull { categoryMap[it] }

                val fallbackDetail = if (parsed.detailText.isNotBlank()) {
                    parsed.detailText
                } else {
                    parser.cleanInlineText(Jsoup.parse(post.content.rendered).text())
                }

                toUpsert.add(
                    FactSheetEntity(
                        id = post.id,
                        slug = post.slug,
                        title = cleanTitle,
                        verdict = parsed.verdict.ifBlank { existing?.verdict.orEmpty() },
                        categoriesJson = json.encodeToString(categoryNames),
                        summaryShort = parsed.summaryShort.ifBlank { existing?.summaryShort.orEmpty() },
                        detailText = fallbackDetail,
                        sourcesJson = json.encodeToString(parsed.sources),
                        url = post.link,
                        modifiedAt = post.modifiedGmt
                    )
                )
                if (existing == null) newlyDiscoveredCount++ else updatedCount++
            }

            if (toUpsert.isNotEmpty()) {
                catalogDao.upsertFactSheets(toUpsert)
            }

            SyncResult.Success(
                totalRemoteSheets = remotePosts.size,
                updatedCount = updatedCount,
                newlyDiscoveredCount = newlyDiscoveredCount
            )
        } catch (e: IOException) {
            SyncResult.Failure(
                "Impossible de joindre faceaunucleaire.fr. Vérifiez votre connexion Internet (${e.localizedMessage ?: "erreur réseau"})."
            )
        } catch (e: Exception) {
            SyncResult.Failure(
                "Erreur lors de la synchronisation du contenu (${e.localizedMessage ?: "données inattendues"})."
            )
        }
    }

    private fun fetchString(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code}")
            }
            return response.body?.string() ?: throw IOException("Réponse vide")
        }
    }

    private fun fetchPageWithTotalPages(url: String): Pair<String, Int> {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code}")
            }
            val totalPages = response.header("X-WP-TotalPages")?.toIntOrNull()?.coerceAtLeast(1) ?: 1
            val body = response.body?.string() ?: throw IOException("Réponse vide")
            return body to totalPages
        }
    }

    companion object {
        private const val API_BASE = "https://faceaunucleaire.fr/wp-json/wp/v2"
        private const val USER_AGENT = "FaceAuNucleaireQuizAndroid/1.0"
    }
}
