package org.voixdunucleaire.faceaunucleaire.quiz.ui.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.voixdunucleaire.faceaunucleaire.quiz.data.local.QuizSessionWithAnswers
import org.voixdunucleaire.faceaunucleaire.quiz.data.prefs.QuestionPoolMode
import org.voixdunucleaire.faceaunucleaire.quiz.ui.components.BrandTagPill
import org.voixdunucleaire.faceaunucleaire.quiz.ui.components.VerdictBadge
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.AssociationRose
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.CharcoalText
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.CorrectGreen
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.DeepTeal
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.MutedSlate
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.OutlineBorder
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.PrimaryTeal
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.PureWhite
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.SoftRoseSurface
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.WarmCream
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.WrongCrimson
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    uiState: HistoryUiState,
    onSelectSession: (Long) -> Unit,
    onDismissDetail: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dateFormat = remember { SimpleDateFormat("dd/MM/yyyy 'à' HH:mm", Locale.FRANCE) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(4.dp))
            HistoryHeroSummaryCard(uiState = uiState)
        }

        item {
            Text(
                text = "Sessions récentes",
                style = MaterialTheme.typography.titleLarge,
                color = DeepTeal,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (uiState.sessions.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, OutlineBorder),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = PrimaryTeal,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "Aucun quiz terminé pour le moment",
                            style = MaterialTheme.typography.titleMedium,
                            color = DeepTeal
                        )
                        Text(
                            text = "Terminez une série de 10 questions dans l'onglet Quiz pour enregistrer votre score et débloquer la révision de vos erreurs.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedSlate
                        )
                    }
                }
            }
        } else {
            items(uiState.sessions, key = { it.session.sessionId }) { sessionWithAnswers ->
                val s = sessionWithAnswers.session
                val modeTitle = QuestionPoolMode.fromStored(s.poolMode).titleFr
                Card(
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, OutlineBorder),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectSession(s.sessionId) }
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = dateFormat.format(Date(s.completedAt)),
                                style = MaterialTheme.typography.labelLarge,
                                color = MutedSlate
                            )
                            BrandTagPill(
                                text = "${s.score} / ${s.totalQuestions}",
                                containerColor = WarmCream,
                                contentColor = DeepTeal
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = s.gradeLabel,
                                style = MaterialTheme.typography.titleMedium,
                                color = DeepTeal
                            )
                            Text(
                                text = modeTitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = PrimaryTeal
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(14.dp)) }
    }

    val openSession = uiState.selectedSession
    if (openSession != null) {
        ModalBottomSheet(
            onDismissRequest = onDismissDetail,
            containerColor = PureWhite
        ) {
            SessionDetailSheet(sessionWithAnswers = openSession)
        }
    }
}

@Composable
private fun HistoryHeroSummaryCard(uiState: HistoryUiState) {
    val stats = uiState.poolStats
    val progress = if (stats.totalQuestions > 0) {
        stats.seenQuestions.toFloat() / stats.totalQuestions.toFloat()
    } else {
        0f
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = DeepTeal),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Votre progression",
                style = MaterialTheme.typography.titleLarge,
                color = PureWhite
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StatColumn(value = "${uiState.totalQuizzes}", label = "Quiz joués")
                StatColumn(value = "${uiState.averagePercent} %", label = "Moyenne")
                StatColumn(value = "${uiState.bestPercent} %", label = "Meilleur score")
            }

            HorizontalDivider(color = PrimaryTeal.copy(alpha = 0.45f))

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Questions explorées",
                        style = MaterialTheme.typography.bodyMedium,
                        color = WarmCream
                    )
                    Text(
                        text = "${stats.seenQuestions} / ${stats.totalQuestions}",
                        style = MaterialTheme.typography.labelLarge,
                        color = PureWhite
                    )
                }
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50)),
                    color = AssociationRose,
                    trackColor = PrimaryTeal.copy(alpha = 0.4f)
                )
            }

            if (stats.currentlyWrongQuestions > 0) {
                BrandTagPill(
                    text = "${stats.currentlyWrongQuestions} question(s) à revoir en priorité",
                    containerColor = SoftRoseSurface,
                    contentColor = AssociationRose
                )
            }
        }
    }
}

@Composable
private fun StatColumn(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            color = WarmCream
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = PureWhite
        )
    }
}

@Composable
private fun SessionDetailSheet(sessionWithAnswers: QuizSessionWithAnswers) {
    val uriHandler = LocalUriHandler.current
    val s = sessionWithAnswers.session

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Détail du quiz — ${s.score} / ${s.totalQuestions} (${s.gradeLabel})",
            style = MaterialTheme.typography.titleLarge,
            color = DeepTeal
        )

        sessionWithAnswers.answers.forEachIndexed { idx, ans ->
            Card(
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                border = BorderStroke(1.dp, OutlineBorder),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (ans.isCorrect) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
                            contentDescription = null,
                            tint = if (ans.isCorrect) CorrectGreen else WrongCrimson,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Question ${idx + 1}",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (ans.isCorrect) CorrectGreen else WrongCrimson
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        if (ans.factSheetVerdict.isNotBlank()) {
                            VerdictBadge(verdict = ans.factSheetVerdict)
                        }
                    }

                    Text(
                        text = ans.questionText,
                        style = MaterialTheme.typography.titleSmall,
                        color = DeepTeal
                    )
                    Text(
                        text = "Votre réponse : ${ans.selectedAnswerText}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (ans.isCorrect) CorrectGreen else WrongCrimson
                    )
                    if (!ans.isCorrect) {
                        Text(
                            text = "Bonne réponse : ${ans.correctAnswerText}",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = CorrectGreen
                        )
                    }
                    Text(
                        text = ans.explanation,
                        style = MaterialTheme.typography.bodySmall,
                        color = CharcoalText
                    )
                    TextButton(onClick = { uriHandler.openUri(ans.factSheetUrl) }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            tint = PrimaryTeal,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = ans.factSheetTitle,
                            color = PrimaryTeal,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(20.dp))
    }
}
