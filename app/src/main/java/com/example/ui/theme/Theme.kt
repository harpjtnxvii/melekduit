package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class CoopAccentColors(
  val ctaContainer: Color,
  val onCtaContainer: Color,
  val ctaSoftContainer: Color,
  val onCtaSoftContainer: Color,
)

val LocalCoopAccentColors = staticCompositionLocalOf {
  CoopAccentColors(
    ctaContainer = CoralCtaLight,
    onCtaContainer = OnCoralCtaLight,
    ctaSoftContainer = CoralContainerLight,
    onCtaSoftContainer = OnCoralContainerLight,
  )
}

private val LightColorScheme = lightColorScheme(
  primary = CoopNavy,
  onPrimary = Color.White,
  primaryContainer = CoopNavyContainer,
  onPrimaryContainer = CoopOnNavyContainer,
  secondary = EmeraldPositive,
  onSecondary = Color.White,
  secondaryContainer = EmeraldContainer,
  onSecondaryContainer = OnEmeraldContainer,
  tertiary = AmberWarning,
  onTertiary = Color.White,
  tertiaryContainer = AmberContainer,
  onTertiaryContainer = OnAmberContainer,
  error = CrimsonError,
  onError = Color.White,
  errorContainer = CrimsonContainer,
  onErrorContainer = OnCrimsonContainer,
  background = WorkspaceLightBg,
  onBackground = Color(0xFF101626),
  surface = WorkspaceLightSurface,
  onSurface = Color(0xFF101626),
  surfaceVariant = WorkspaceLightSurfaceVariant,
  onSurfaceVariant = Color(0xFF52586D),
  surfaceContainerLow = Color(0xFFFAF9FE),
  surfaceContainer = Color(0xFFF1F1F8),
  surfaceContainerHigh = Color(0xFFE7E7F1),
  outline = OutlineLight,
  outlineVariant = OutlineVariantLight,
)

private val LightHighContrastColorScheme = lightColorScheme(
  primary = HighContrastNavy,
  onPrimary = Color.White,
  primaryContainer = Color(0xFFCDE0FF),
  onPrimaryContainer = Color(0xFF020C1E),
  secondary = HighContrastEmerald,
  onSecondary = Color.White,
  secondaryContainer = Color(0xFFB7F4D8),
  onSecondaryContainer = Color(0xFF022619),
  tertiary = HighContrastAmber,
  onTertiary = Color.White,
  tertiaryContainer = Color(0xFFFDE0B8),
  onTertiaryContainer = Color(0xFF3E1202),
  error = HighContrastCrimson,
  onError = Color.White,
  errorContainer = Color(0xFFFCC8C8),
  onErrorContainer = Color(0xFF450707),
  background = Color(0xFFFFFFFF),
  onBackground = Color(0xFF020617),
  surface = Color(0xFFFFFFFF),
  onSurface = Color(0xFF020617),
  surfaceVariant = Color(0xFFE2E8F0),
  onSurfaceVariant = Color(0xFF1E293B),
  surfaceContainerLow = Color(0xFFF8FAFC),
  surfaceContainer = Color(0xFFEFF4FA),
  surfaceContainerHigh = Color(0xFFE2E8F0),
  outline = HighContrastLightOutline,
  outlineVariant = Color(0xFF64748B),
)

private val DarkColorScheme = darkColorScheme(
  primary = Color(0xFF7DB2FF),
  onPrimary = Color(0xFF06162B),
  primaryContainer = Color(0xFF192B4D),
  onPrimaryContainer = Color(0xFFE2ECFF),
  secondary = Color(0xFF34D399),
  onSecondary = Color(0xFF022C22),
  secondaryContainer = Color(0xFF064E3B),
  onSecondaryContainer = Color(0xFFD1FAE5),
  tertiary = Color(0xFFFBBF24),
  onTertiary = Color(0xFF451A03),
  tertiaryContainer = Color(0xFF78350F),
  onTertiaryContainer = Color(0xFFFEF3C7),
  error = Color(0xFFF87171),
  onError = Color(0xFF450A0A),
  errorContainer = Color(0xFF7F1D1D),
  onErrorContainer = Color(0xFFFEE2E2),
  background = WorkspaceDarkBg,
  onBackground = Color(0xFFF8FAFC),
  surface = WorkspaceDarkSurface,
  onSurface = Color(0xFFF1F5F9),
  surfaceVariant = WorkspaceDarkSurfaceVariant,
  onSurfaceVariant = Color(0xFF94A3B8),
  surfaceContainerLow = Color(0xFF0B111E),
  surfaceContainer = Color(0xFF121A2C),
  surfaceContainerHigh = Color(0xFF1C253B),
  outline = OutlineDark,
  outlineVariant = OutlineVariantDark,
)

private val DarkHighContrastColorScheme = darkColorScheme(
  primary = Color(0xFF93C5FD),
  onPrimary = Color(0xFF020A17),
  primaryContainer = Color(0xFF1D4ED8),
  onPrimaryContainer = Color(0xFFFFFFFF),
  secondary = Color(0xFF6EE7B7),
  onSecondary = Color(0xFF011F17),
  secondaryContainer = Color(0xFF047857),
  onSecondaryContainer = Color(0xFFFFFFFF),
  tertiary = Color(0xFFFDE047),
  onTertiary = Color(0xFF2B1301),
  tertiaryContainer = Color(0xFFB45309),
  onTertiaryContainer = Color(0xFFFFFFFF),
  error = Color(0xFFFCA5A5),
  onError = Color(0xFF2E0404),
  errorContainer = Color(0xFFB91C1C),
  onErrorContainer = Color(0xFFFFFFFF),
  background = Color(0xFF000000),
  onBackground = Color(0xFFFFFFFF),
  surface = Color(0xFF0A101E),
  onSurface = Color(0xFFFFFFFF),
  surfaceVariant = Color(0xFF182235),
  onSurfaceVariant = Color(0xFFE2E8F0),
  surfaceContainerLow = Color(0xFF060B16),
  surfaceContainer = Color(0xFF0F172A),
  surfaceContainerHigh = Color(0xFF1E293B),
  outline = HighContrastDarkOutline,
  outlineVariant = Color(0xFF64748B),
)

val CoopShapes = Shapes(
  small = RoundedCornerShape(14.dp),
  medium = RoundedCornerShape(20.dp),
  large = RoundedCornerShape(26.dp),
)

@Composable
fun MelekDuitTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  highContrast: Boolean = false,
  language: AppLanguage = AppLanguage.EN,
  content: @Composable () -> Unit,
) {
  val colorScheme = when {
    darkTheme && highContrast -> DarkHighContrastColorScheme
    darkTheme -> DarkColorScheme
    highContrast -> LightHighContrastColorScheme
    else -> LightColorScheme
  }
  val accentColors = when {
    darkTheme && highContrast -> CoopAccentColors(
      ctaContainer = Color(0xFFFF9B7A),
      onCtaContainer = Color(0xFF1F0600),
      ctaSoftContainer = Color(0xFF5A1C08),
      onCtaSoftContainer = Color(0xFFFFFFFF),
    )
    darkTheme -> CoopAccentColors(
      ctaContainer = CoralCtaDark,
      onCtaContainer = OnCoralCtaDark,
      ctaSoftContainer = Color(0xFF3E190C),
      onCtaSoftContainer = Color(0xFFFFC7B3),
    )
    highContrast -> CoopAccentColors(
      ctaContainer = Color(0xFFB83308),
      onCtaContainer = Color.White,
      ctaSoftContainer = Color(0xFFFFD8CB),
      onCtaSoftContainer = Color(0xFF420D00),
    )
    else -> CoopAccentColors(
      ctaContainer = CoralCtaLight,
      onCtaContainer = OnCoralCtaLight,
      ctaSoftContainer = CoralContainerLight,
      onCtaSoftContainer = OnCoralContainerLight,
    )
  }
  val strings = if (language == AppLanguage.ID) IdStrings else EnStrings
  CompositionLocalProvider(
    LocalCoopStrings provides strings,
    LocalHighContrast provides highContrast,
    LocalCoopAccentColors provides accentColors,
  ) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = Typography,
      shapes = CoopShapes,
      content = content,
    )
  }
}
