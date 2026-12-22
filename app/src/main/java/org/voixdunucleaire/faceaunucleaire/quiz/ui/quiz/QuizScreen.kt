package org.voixdunucleaire.faceaunucleaire.quiz.ui.quiz

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.voixdunucleaire.faceaunucleaire.quiz.data.RecordedAnswerInput
import org.voixdunucleaire.faceaunucleaire.quiz.data.prefs.QuestionPoolMode
import org.voixdunucleaire.faceaunucleaire.quiz.domain.PoolNotice
import org.voixdunucleaire.faceaunucleaire.quiz.domain.PreparedQuiz
import org.voixdunucleaire.faceaunucleaire.quiz.domain.PreparedQuizQuestion
import org.voixdunucleaire.faceaunucleaire.quiz.domain.QuizGrade
import org.voixdunucleaire.faceaunucleaire.quiz.ui.components.BrandTagPill
import org.voixdunucleaire.faceaunucleaire.quiz.ui.components.ReviewNeededPill
import org.voixdunucleaire.faceaunucleaire.quiz.ui.components.VerdictBadge
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.AssociationRose
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.CharcoalText
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.CorrectGreen
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.CorrectGreenBg
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.DeepTeal
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.MutedSlate
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.OutlineBorder
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.PrimaryTeal
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.PureWhite
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.SoftRoseSurface
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.SoftTealSurface
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.WarmCream
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.WarmSand
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.WrongCrimson
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.WrongCrimsonBg

@Composable
fun QuizScreen(
    uiState: QuizUiState,
    onSelectAnswer: (Int) -> Unit,
    onToggleSummary: () -> Unit,
    onAdvanceOrFinish: () -> Unit,
    onStartNewQuiz: () -> Unit,
    onSwitchModeAndStart: (QuestionPoolMode) -> Unit,
    onResetProgressAndStart: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        when {
            uiState.isLoading -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator(color = PrimaryTeal)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Préparation de vos 10 questions…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSlate
                    )
                }
            }

            uiState.completedGrade != null -> {
                QuizResultsContent(
                    grade = uiState.completedGrade,
                    mode = uiState.poolMode,
                    answers = uiState.answeredInputs,
                    onStartNewQuiz = onStartNewQuiz,
                    onPracticeErrors = { onSwitchModeAndStart(QuestionPoolMode.OLD_ONLY) }
                )
            }

            uiState.preparedQuiz == null || uiState.preparedQuiz.questions.isEmpty() -> {
                EmptyPoolContent(
                    mode = uiState.poolMode,
                    notice = uiState.preparedQuiz?.poolNotice ?: PoolNotice.NoQuestionsInCatalog,
                    onSwitchModeAndStart = onSwitchModeAndStart,
                    onResetProgressAndStart = onResetProgressAndStart
                )
            }

            else -> {
                val quiz = uiState.preparedQuiz
                val question = uiState.currentQuestion ?: return
                ActiveQuestionContent(
                    quiz = quiz,
                    question = question,
                    questionIndex = uiState.currentQuestionIndex,
                    selectedDisplayIndex = uiState.selectedDisplayIndex,
                    isLastQuestion = uiState.isLastQuestion,
                    isSummaryExpanded = uiState.isSheetSummaryExpanded,
                    onSelectAnswer = onSelectAnswer,
                    onToggleSummary = onToggleSummary,
                    onAdvanceOrFinish = onAdvanceOrFinish
                )
            }
        }
    }
}

@Composable
private fun ActiveQuestionContent(
    quiz: PreparedQuiz,
    question: PreparedQuizQuestion,
    questionIndex: Int,
    selectedDisplayIndex: Int?,
    isLastQuestion: Boolean,
    isSummaryExpanded: Boolean,
    onSelectAnswer: (Int) -> Unit,
    onToggleSummary: () -> Unit,
    onAdvanceOrFinish: () -> Unit
) {
    val total = quiz.questions.size
    val isAnswered = selectedDisplayIndex != null
    val uriHandler = LocalUriHandler.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Progress & Mode Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BrandTagPill(
                text = quiz.mode.titleFr,
                containerColor = WarmCream,
                contentColor = DeepTeal
            )
            Text(
                text = "Question ${questionIndex + 1} / $total",
                style = MaterialTheme.typography.titleSmall,
                color = DeepTeal
            )
        }

        LinearProgressIndicator(
            progress = { (questionIndex + 1).toFloat() / total.toFloat() },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(50)),
            color = PrimaryTeal,
            trackColor = OutlineBorder
        )

        if (quiz.poolNotice is PoolNotice.FewerThanRequested && questionIndex == 0) {
            Surface(
                color = SoftTealSurface,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = PrimaryTeal,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${quiz.poolNotice.availableCount} question(s) disponible(s) dans ce mode (sur ${quiz.poolNotice.requestedCount} demandées).",
                        style = MaterialTheme.typography.bodySmall,
                        color = DeepTeal
                    )
                }
            }
        }

        // Category + Optional "À revoir" badge
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BrandTagPill(text = question.factSheetCategory)
            if (question.wasPreviouslyWrong) {
                ReviewNeededPill()
            }
        }

        // Prompt Card
        Card(
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            border = BorderStroke(1.dp, OutlineBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = question.prompt,
                style = MaterialTheme.typography.headlineSmall,
                color = DeepTeal,
                modifier = Modifier.padding(18.dp)
            )
        }

        // 4 Answer Options
        val letters = listOf("A", "B", "C", "D")
        question.displayChoices.forEachIndexed { index, choiceText ->
            val isCorrectOption = index == question.correctDisplayIndex
            val isSelectedOption = index == selectedDisplayIndex

            val containerColor: Color
            val borderColor: Color
            val badgeBg: Color
            val badgeTextColor: Color
            val alphaValue: Float

            if (!isAnswered) {
                containerColor = PureWhite
                borderColor = OutlineBorder
                badgeBg = SoftTealSurface
                badgeTextColor = DeepTeal
                alphaValue = 1f
            } else when {
                isCorrectOption -> {
                    containerColor = CorrectGreenBg
                    borderColor = CorrectGreen
                    badgeBg = CorrectGreen
                    badgeTextColor = PureWhite
                    alphaValue = 1f
                }
                isSelectedOption -> {
                    containerColor = WrongCrimsonBg
                    borderColor = WrongCrimson
                    badgeBg = WrongCrimson
                    badgeTextColor = PureWhite
                    alphaValue = 1f
                }
                else -> {
                    containerColor = PureWhite
                    borderColor = OutlineBorder
                    badgeBg = WarmSand
                    badgeTextColor = MutedSlate
                    alphaValue = 0.65f
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = containerColor),
                border = BorderStroke(if (isAnswered && (isCorrectOption || isSelectedOption)) 2.dp else 1.dp, borderColor),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(alphaValue)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(enabled = !isAnswered) { onSelectAnswer(index) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(badgeBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = letters.getOrElse(index) { "${index + 1}" },
                            style = MaterialTheme.typography.labelLarge,
                            color = badgeTextColor
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = choiceText,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = if (isAnswered && isCorrectOption) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = CharcoalText,
                        modifier = Modifier.weight(1f)
                    )
                    if (isAnswered && isCorrectOption) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Bonne réponse",
                            tint = CorrectGreen
                        )
                    } else if (isAnswered && isSelectedOption && !isCorrectOption) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Rounded.Cancel,
                            contentDescription = "Mauvaise réponse",
                            tint = WrongCrimson
                        )
                    }
                }
            }
        }

        // Instant Explanation & Fact Sheet Source Card
        AnimatedVisibility(visible = isAnswered) {
            val wasCorrect = selectedDisplayIndex == question.correctDisplayIndex
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = WarmSand),
                    border = BorderStroke(1.dp, OutlineBorder),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (wasCorrect) "Bonne réponse !" else "Pas tout à fait…",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (wasCorrect) CorrectGreen else WrongCrimson
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            VerdictBadge(verdict = question.factSheetVerdict)
                        }

                        Text(
                            text = "Idée reçue : « ${question.factSheetTitle} »",
                            style = MaterialTheme.typography.labelLarge,
                            color = DeepTeal
                        )

                        Text(
                            text = question.explanation,
                            style = MaterialTheme.typography.bodyMedium,
                            color = CharcoalText
                        )

                        if (question.factSheetSummaryShort.isNotBlank()) {
                            HorizontalDivider(color = OutlineBorder)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onToggleSummary() }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "En bref (fiche Face au Nucléaire)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = PrimaryTeal
                                )
                                Icon(
                                    imageVector = if (isSummaryExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                    tint = PrimaryTeal
                                )
                            }
                            AnimatedVisibility(visible = isSummaryExpanded) {
                                Text(
                                    text = question.factSheetSummaryShort,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MutedSlate
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = { uriHandler.openUri(question.factSheetUrl) },
                            border = BorderStroke(1.dp, PrimaryTeal),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = PrimaryTeal),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Lire la fiche complète sur FaceAuNucleaire.fr")
                        }
                    }
                }

                Button(
                    onClick = onAdvanceOrFinish,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AssociationRose,
                        contentColor = PureWhite
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Text(
                        text = if (isLastQuestion) "Voir mon résultat" else "Question suivante",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun QuizResultsContent(
    grade: QuizGrade,
    mode: QuestionPoolMode,
    answers: List<RecordedAnswerInput>,
    onStartNewQuiz: () -> Unit,
    onPracticeErrors: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    val hasErrors = answers.any { !it.isCorrect }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Branded Grade Summary Hero
        Card(
            colors = CardDefaults.cardColors(containerColor = DeepTeal),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BrandTagPill(
                    text = mode.titleFr,
                    containerColor = PrimaryTeal,
                    contentColor = PureWhite
                )
                Text(
                    text = "${grade.correctCount} / ${grade.totalCount}",
                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                    color = WarmCream
                )
                Text(
                    text = "${grade.percentage} % — ${grade.labelFr}",
                    style = MaterialTheme.typography.headlineSmall,
                    color = PureWhite
                )
                Text(
                    text = grade.encouragementFr,
                    style = MaterialTheme.typography.bodyMedium,
                    color = WarmCream
                )
            }
        }

        // Action Buttons
        Button(
            onClick = onStartNewQuiz,
            colors = ButtonDefaults.buttonColors(
                containerColor = AssociationRose,
                contentColor = PureWhite
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            Icon(imageVector = Icons.Rounded.Refresh, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Nouveau quiz", style = MaterialTheme.typography.titleMedium)
        }

        if (hasErrors) {
            OutlinedButton(
                onClick = onPracticeErrors,
                border = BorderStroke(1.dp, PrimaryTeal),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = DeepTeal),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(imageVector = Icons.Rounded.School, contentDescription = null, tint = PrimaryTeal)
                Spacer(modifier = Modifier.width(8.dp))
                Text("S'entraîner sur mes questions déjà vues")
            }
        }

        Text(
            text = "Récapitulatif des réponses",
            style = MaterialTheme.typography.titleLarge,
            color = DeepTeal,
            modifier = Modifier.padding(top = 6.dp)
        )

        answers.forEachIndexed { index, input ->
            val q = input.question
            val selectedText = q.displayChoices.getOrNull(input.selectedDisplayIndex).orEmpty()
            val correctText = q.displayChoices.getOrNull(q.correctDisplayIndex).orEmpty()

            Card(
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                border = BorderStroke(1.dp, if (input.isCorrect) CorrectGreen.copy(alpha = 0.4f) else WrongCrimson.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (input.isCorrect) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
                            contentDescription = null,
                            tint = if (input.isCorrect) CorrectGreen else WrongCrimson,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Question ${index + 1}",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (input.isCorrect) CorrectGreen else WrongCrimson
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        VerdictBadge(verdict = q.factSheetVerdict)
                    }

                    Text(
                        text = q.prompt,
                        style = MaterialTheme.typography.titleSmall,
                        color = DeepTeal
                    )

                    Text(
                        text = "Votre réponse : $selectedText",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (input.isCorrect) CorrectGreen else WrongCrimson
                    )

                    if (!input.isCorrect) {
                        Text(
                            text = "Bonne réponse : $correctText",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = CorrectGreen
                        )
                    }

                    Text(
                        text = q.explanation,
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlate
                    )

                    TextButton(
                        onClick = { uriHandler.openUri(q.factSheetUrl) }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            tint = PrimaryTeal,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Fiche : ${q.factSheetTitle}",
                            color = PrimaryTeal,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyPoolContent(
    mode: QuestionPoolMode,
    notice: PoolNotice,
    onSwitchModeAndStart: (QuestionPoolMode) -> Unit,
    onResetProgressAndStart: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            border = BorderStroke(1.dp, OutlineBorder),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                BrandTagPill(
                    text = mode.titleFr,
                    containerColor = SoftRoseSurface,
                    contentColor = AssociationRose
                )
                when (notice) {
                    PoolNotice.NoNewQuestionsLeft -> {
                        Text(
                            text = "Toutes les questions ont été vues !",
                            style = MaterialTheme.typography.headlineSmall,
                            color = DeepTeal
                        )
                        Text(
                            text = "Vous avez déjà répondu à l'ensemble des questions du catalogue actuel. Passez en mode entraînement pour consolider vos réponses ou réinitialisez l'historique.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedSlate
                        )
                        Button(
                            onClick = { onSwitchModeAndStart(QuestionPoolMode.OLD_ONLY) },
                            colors = ButtonDefaults.buttonColors(containerColor = AssociationRose, contentColor = PureWhite),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Réviser les questions déjà vues")
                        }
                        OutlinedButton(
                            onClick = { onSwitchModeAndStart(QuestionPoolMode.MIXED) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Passer au mode « Nouvelles et déjà vues »")
                        }
                        TextButton(onClick = onResetProgressAndStart) {
                            Text("Réinitialiser l'historique", color = PrimaryTeal)
                        }
                    }

                    PoolNotice.NoHistoryYet -> {
                        Text(
                            text = "Aucune question déjà vue",
                            style = MaterialTheme.typography.headlineSmall,
                            color = DeepTeal
                        )
                        Text(
                            text = "Complétez d'abord un premier quiz avec de nouvelles questions pour constituer votre historique de révision.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedSlate
                        )
                        Button(
                            onClick = { onSwitchModeAndStart(QuestionPoolMode.NEW_ONLY) },
                            colors = ButtonDefaults.buttonColors(containerColor = AssociationRose, contentColor = PureWhite),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Démarrer avec de nouvelles questions")
                        }
                    }

                    else -> {
                        Text(
                            text = "Aucune question disponible",
                            style = MaterialTheme.typography.headlineSmall,
                            color = DeepTeal
                        )
                        Text(
                            text = "Impossible de charger les questions pour le moment.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedSlate
                        )
                    }
                }
            }
        }
    }
}
