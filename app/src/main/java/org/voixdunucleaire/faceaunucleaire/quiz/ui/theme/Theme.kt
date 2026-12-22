package org.voixdunucleaire.faceaunucleaire.quiz.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val BrandColorScheme = lightColorScheme(
    primary = DeepTeal,
    onPrimary = PureWhite,
    primaryContainer = SoftTealSurface,
    onPrimaryContainer = DeepTeal,
    secondary = PrimaryTeal,
    onSecondary = PureWhite,
    secondaryContainer = WarmCream,
    onSecondaryContainer = DeepTeal,
    tertiary = AssociationRose,
    onTertiary = PureWhite,
    tertiaryContainer = SoftRoseSurface,
    onTertiaryContainer = AssociationRose,
    background = WarmAlabaster,
    onBackground = CharcoalText,
    surface = PureWhite,
    onSurface = CharcoalText,
    surfaceVariant = WarmSand,
    onSurfaceVariant = MutedSlate,
    outline = OutlineBorder,
    error = WrongCrimson,
    onError = PureWhite,
    errorContainer = WrongCrimsonBg,
    onErrorContainer = WrongCrimson
)

@Composable
fun FaceAuNucleaireTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BrandColorScheme,
        typography = AppTypography,
        content = content
    )
}
