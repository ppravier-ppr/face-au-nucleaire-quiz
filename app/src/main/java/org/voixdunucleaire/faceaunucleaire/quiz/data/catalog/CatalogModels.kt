package org.voixdunucleaire.faceaunucleaire.quiz.data.catalog

import kotlinx.serialization.Serializable

@Serializable
data class CatalogFileDto(
    val schemaVersion: Int,
    val catalogVersion: String,
    val generatedAt: String,
    val sourceSite: String,
    val factSheets: List<FactSheetDto>,
    val questions: List<QuestionDto>
)

@Serializable
data class FactSheetDto(
    val id: Int,
    val slug: String,
    val title: String,
    val verdict: String,
    val categories: List<String> = emptyList(),
    val summaryShort: String,
    val detailText: String,
    val sources: List<String> = emptyList(),
    val url: String,
    val modifiedAt: String = ""
)

@Serializable
data class QuestionDto(
    val id: String,
    val factSheetId: Int,
    val question: String,
    val choices: List<String>,
    val correctIndex: Int,
    val explanation: String,
    val reviewStatus: String = "draft_ai"
)
