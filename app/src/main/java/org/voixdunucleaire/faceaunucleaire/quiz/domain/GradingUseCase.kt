package org.voixdunucleaire.faceaunucleaire.quiz.domain

import kotlin.math.roundToInt

class GradingUseCase {
    fun grade(correctCount: Int, totalCount: Int): QuizGrade {
        if (totalCount <= 0) {
            return QuizGrade(
                correctCount = 0,
                totalCount = 0,
                percentage = 0,
                labelFr = "À approfondir",
                encouragementFr = "Lancez un quiz pour démarrer votre entraînement."
            )
        }
        val clampedCorrect = correctCount.coerceIn(0, totalCount)
        val percentage = ((clampedCorrect.toDouble() / totalCount.toDouble()) * 100.0).roundToInt()
        val (labelFr, encouragementFr) = when {
            percentage == 100 -> "Expert du nucléaire !" to
                "Sans faute ! Vous maîtrisez parfaitement les fiches sourcées de Face au Nucléaire."
            percentage >= 80 -> "Très solide !" to
                "Excellente maîtrise des faits et des ordres de grandeur pour porter la parole scientifique."
            percentage >= 60 -> "Bon niveau" to
                "De solides bases. Consultez les fiches associées aux questions manquées pour vous perfectionner."
            percentage >= 40 -> "En progrès" to
                "Plusieurs idées reçues restent piégeuses : le mode révision vous aidera à les consolider."
            else -> "À approfondir" to
                "Prenez le temps de lire les explications et utilisez le mode « Questions déjà vues » pour réviser vos erreurs."
        }
        return QuizGrade(
            correctCount = clampedCorrect,
            totalCount = totalCount,
            percentage = percentage,
            labelFr = labelFr,
            encouragementFr = encouragementFr
        )
    }
}
