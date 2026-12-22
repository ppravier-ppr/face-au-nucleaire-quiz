package org.voixdunucleaire.faceaunucleaire.quiz.data.prefs

enum class QuestionPoolMode(
    val titleFr: String,
    val descriptionFr: String
) {
    NEW_ONLY(
        titleFr = "Nouvelles questions uniquement",
        descriptionFr = "Propose uniquement des questions auxquelles vous n'avez pas encore répondu."
    ),
    MIXED(
        titleFr = "Nouvelles et déjà vues",
        descriptionFr = "Combine nouvelles questions et révision prioritaire de vos erreurs passées."
    ),
    OLD_ONLY(
        titleFr = "Questions déjà vues uniquement",
        descriptionFr = "Mode entraînement : révise les questions déjà vues, en priorité celles ratées."
    );

    companion object {
        fun fromStored(value: String?): QuestionPoolMode =
            entries.firstOrNull { it.name == value } ?: NEW_ONLY
    }
}
