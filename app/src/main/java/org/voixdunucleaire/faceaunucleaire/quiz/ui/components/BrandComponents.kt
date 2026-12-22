package org.voixdunucleaire.faceaunucleaire.quiz.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.AssociationRose
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.DeepTeal
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.PureWhite
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.SoftRoseSurface
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.SoftTealSurface
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.VerdictBiaiseBg
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.VerdictFauxBg
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.VerdictIncompletBg
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.VerdictTrompeurBg
import org.voixdunucleaire.faceaunucleaire.quiz.ui.theme.VerdictVraiBg

@Composable
fun VerdictBadge(verdict: String, modifier: Modifier = Modifier) {
    val bgColor = when (verdict.trim().lowercase()) {
        "faux" -> VerdictFauxBg
        "vrai" -> VerdictVraiBg
        "biaisé", "biaise" -> VerdictBiaiseBg
        "trompeur" -> VerdictTrompeurBg
        "incomplet" -> VerdictIncompletBg
        else -> DeepTeal
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bgColor)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = verdict.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = PureWhite
        )
    }
}

@Composable
fun BrandTagPill(
    text: String,
    containerColor: Color = SoftTealSurface,
    contentColor: Color = DeepTeal,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(containerColor)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = contentColor
        )
    }
}

@Composable
fun ReviewNeededPill(modifier: Modifier = Modifier) {
    BrandTagPill(
        text = "À revoir",
        containerColor = SoftRoseSurface,
        contentColor = AssociationRose,
        modifier = modifier
    )
}
