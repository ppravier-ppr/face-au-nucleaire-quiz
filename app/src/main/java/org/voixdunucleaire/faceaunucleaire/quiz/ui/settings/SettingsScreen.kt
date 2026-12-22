package org.voixdunucleaire.faceaunucleaire.quiz.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import org.voixdunucleaire.faceaunucleaire.quiz.R
import org.voixdunucleaire.faceaunucleaire.quiz.data.prefs.QuestionPoolMode
import org.voixdunucleaire.faceaunucleaire.quiz.ui.components.BrandTagPill
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.AssociationRose
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.CharcoalText
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.DeepTeal
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.MutedSlate
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.OutlineBorder
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.PrimaryTeal
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.PureWhite
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.SoftTealSurface
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.WarmCream
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.WrongCrimson
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.WrongCrimsonBg
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onSelectPoolMode: (QuestionPoolMode) -> Unit,
    onLaunchQuizWithSelectedMode: () -> Unit,
    onSyncNow: () -> Unit,
    onResetProgress: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showResetDialog by remember { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    val stats = uiState.poolStats
    val prefs = uiState.preferences
    val dateFormat = remember { SimpleDateFormat("dd/MM/yyyy 'à' HH:mm", Locale.FRANCE) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (uiState.statusBanner != null) {
            Surface(
                color = if (uiState.isStatusError) WrongCrimsonBg else SoftTealSurface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = uiState.statusBanner,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (uiState.isStatusError) WrongCrimson else DeepTeal,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }

        // Section 1: Pool Mode Configuration
        Text(
            text = "Mode de sélection des questions",
            style = MaterialTheme.typography.titleLarge,
            color = DeepTeal
        )

        QuestionPoolMode.entries.forEach { mode ->
            val selected = prefs.poolMode == mode
            val badgeText = when (mode) {
                QuestionPoolMode.NEW_ONLY -> "${stats.unseenQuestions} nouvelle(s)"
                QuestionPoolMode.MIXED -> "${stats.totalQuestions} disponibles"
                QuestionPoolMode.OLD_ONLY -> "${stats.seenQuestions} vue(s) dont ${stats.currentlyWrongQuestions} à revoir"
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = if (selected) SoftTealSurface else PureWhite),
                border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) PrimaryTeal else OutlineBorder),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelectPoolMode(mode) }
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    RadioButton(
                        selected = selected,
                        onClick = { onSelectPoolMode(mode) },
                        colors = RadioButtonDefaults.colors(selectedColor = PrimaryTeal)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = mode.titleFr,
                            style = MaterialTheme.typography.titleMedium,
                            color = DeepTeal
                        )
                        Text(
                            text = mode.descriptionFr,
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSlate
                        )
                        BrandTagPill(
                            text = badgeText,
                            containerColor = WarmCream,
                            contentColor = DeepTeal
                        )
                    }
                }
            }
        }

        Button(
            onClick = onLaunchQuizWithSelectedMode,
            colors = ButtonDefaults.buttonColors(containerColor = AssociationRose, contentColor = PureWhite),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Icon(imageVector = Icons.Rounded.PlayArrow, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Lancer un quiz avec ce mode", style = MaterialTheme.typography.titleMedium)
        }

        // Section 2: Sync with faceaunucleaire.fr
        Text(
            text = "Contenu Face au Nucléaire",
            style = MaterialTheme.typography.titleLarge,
            color = DeepTeal,
            modifier = Modifier.padding(top = 6.dp)
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            border = BorderStroke(1.dp, OutlineBorder),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "${stats.totalFactSheets} fiches sourcées • ${stats.totalQuestions} questions QCM",
                    style = MaterialTheme.typography.titleSmall,
                    color = DeepTeal
                )
                if (prefs.seededCatalogVersion.isNotBlank()) {
                    Text(
                        text = "Catalogue embarqué : ${prefs.seededCatalogVersion}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlate
                    )
                }
                if (prefs.lastSyncTimestamp > 0L) {
                    Text(
                        text = "Dernière vérification (${dateFormat.format(Date(prefs.lastSyncTimestamp))}) : ${prefs.lastSyncSummary}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlate
                    )
                }

                OutlinedButton(
                    onClick = onSyncNow,
                    enabled = !uiState.isSyncing,
                    border = BorderStroke(1.dp, PrimaryTeal),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = PrimaryTeal),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (uiState.isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = PrimaryTeal
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Synchronisation en cours…")
                    } else {
                        Icon(imageVector = Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Mettre à jour depuis faceaunucleaire.fr")
                    }
                }
            }
        }

        // Section 3: Reset Progress
        OutlinedButton(
            onClick = { showResetDialog = true },
            border = BorderStroke(1.dp, WrongCrimson),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = WrongCrimson),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(imageVector = Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Réinitialiser l'historique et les scores")
        }

        // Section 4: Brand Attribution & Privacy
        Card(
            colors = CardDefaults.cardColors(containerColor = DeepTeal),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.logo_voix_white),
                        contentDescription = "Logo Les Voix du Nucléaire",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.height(38.dp)
                    )
                    Image(
                        painter = painterResource(id = R.drawable.logo_fan_white),
                        contentDescription = "Logo Face au Nucléaire",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.height(34.dp)
                    )
                }
                Text(
                    text = "Les Voix du Nucléaire — Version pilote membres",
                    style = MaterialTheme.typography.titleSmall,
                    color = WarmCream
                )
                Text(
                    text = "Application pédagogique s'appuyant sur les fiches sourcées de FaceAuNucleaire.fr. Vos scores et votre historique restent stockés uniquement sur votre appareil.",
                    style = MaterialTheme.typography.bodySmall,
                    color = PureWhite
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextButton(onClick = { uriHandler.openUri("https://faceaunucleaire.fr/") }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            tint = WarmCream,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("FaceAuNucleaire.fr", color = WarmCream)
                    }
                    TextButton(onClick = { uriHandler.openUri("https://www.voix-du-nucleaire.org/") }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            tint = WarmCream,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Voix du Nucléaire", color = WarmCream)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Réinitialiser l'historique ?", color = DeepTeal) },
            text = {
                Text(
                    "Tous vos scores enregistrés et votre suivi des questions déjà vues seront effacés sur cet appareil. Les fiches et questions du quiz seront conservées.",
                    color = CharcoalText
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetDialog = false
                        onResetProgress()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WrongCrimson, contentColor = PureWhite)
                ) {
                    Text("Réinitialiser")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Annuler", color = DeepTeal)
                }
            }
        )
    }
}
