package com.finanzas.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.finanzas.app.R

/**
 * Identidad visual "Mis Finanzas":
 * tinta azul noche + turquesa (confianza y calma), con acentos menta/coral para entradas y salidas.
 */
object Brand {
    val Ink = Color(0xFF0B1220)
    val Night = Color(0xFF0F172A)
    val Teal = Color(0xFF14B8A6)
    val TealDeep = Color(0xFF0F766E)
    val Mint = Color(0xFF5EEAD4)
    val Coral = Color(0xFFFF6B6B)
    val Sun = Color(0xFFFBBF24)
    val Sky = Color(0xFF60A5FA)

    /** Degradado de la tarjeta principal. */
    val HeroGradient = Brush.linearGradient(listOf(Color(0xFF0F172A), Color(0xFF134E4A), Color(0xFF0F766E)))
}

private val LightColors = lightColorScheme(
    primary = Color(0xFF0F766E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCCFBF1),
    onPrimaryContainer = Color(0xFF042F2E),
    secondary = Color(0xFF334155),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE2E8F0),
    onSecondaryContainer = Color(0xFF0F172A),
    tertiary = Color(0xFFB45309),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF451A03),
    background = Color(0xFFF5F7FB),
    onBackground = Brand.Ink,
    surface = Color(0xFFF5F7FB),
    onSurface = Brand.Ink,
    surfaceVariant = Color(0xFFE9EEF5),
    onSurfaceVariant = Color(0xFF5B6475),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFEEF2F7),
    surfaceContainerHigh = Color(0xFFE6EBF2),
    surfaceContainerHighest = Color(0xFFDDE3EC),
    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFFE2E8F0),
    error = Color(0xFFDC2626),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF450A0A),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF2DD4BF),
    onPrimary = Color(0xFF042F2E),
    primaryContainer = Color(0xFF134E4A),
    onPrimaryContainer = Color(0xFFCCFBF1),
    secondary = Color(0xFF94A3B8),
    onSecondary = Color(0xFF0F172A),
    secondaryContainer = Color(0xFF1E293B),
    onSecondaryContainer = Color(0xFFE2E8F0),
    tertiary = Color(0xFFFBBF24),
    onTertiary = Color(0xFF451A03),
    tertiaryContainer = Color(0xFF422006),
    onTertiaryContainer = Color(0xFFFEF3C7),
    background = Brand.Ink,
    onBackground = Color(0xFFE6EAF2),
    surface = Brand.Ink,
    onSurface = Color(0xFFE6EAF2),
    surfaceVariant = Color(0xFF1E2A44),
    onSurfaceVariant = Color(0xFF94A3B8),
    surfaceContainerLowest = Color(0xFF080D18),
    surfaceContainerLow = Color(0xFF131C2E),
    surfaceContainer = Color(0xFF18233A),
    surfaceContainerHigh = Color(0xFF1E2A44),
    surfaceContainerHighest = Color(0xFF26324A),
    outline = Color(0xFF334155),
    outlineVariant = Color(0xFF26324A),
    error = Color(0xFFF87171),
    errorContainer = Color(0xFF450A0A),
    onErrorContainer = Color(0xFFFEE2E2),
)

// ---- Colores con significado (se ajustan a modo claro/oscuro para buen contraste) ----
val IncomeColor: Color @Composable @ReadOnlyComposable get() = if (LocalDarkTheme.current) Color(0xFF4ADE80) else Color(0xFF15803D)
val ExpenseColor: Color @Composable @ReadOnlyComposable get() = if (LocalDarkTheme.current) Color(0xFFF87171) else Color(0xFFDC2626)
val NeedsColor: Color @Composable @ReadOnlyComposable get() = if (LocalDarkTheme.current) Color(0xFF60A5FA) else Color(0xFF2563EB)
val WantsColor: Color @Composable @ReadOnlyComposable get() = if (LocalDarkTheme.current) Color(0xFFFBBF24) else Color(0xFFD97706)
val SavingsColor: Color @Composable @ReadOnlyComposable get() = if (LocalDarkTheme.current) Color(0xFF2DD4BF) else Color(0xFF0D9488)

@Composable
@ReadOnlyComposable
fun sectionColor(section: String): Color = when (section) {
    com.finanzas.app.data.Categories.NEEDS -> NeedsColor
    com.finanzas.app.data.Categories.WANTS -> WantsColor
    com.finanzas.app.data.Categories.SAVINGS -> SavingsColor
    else -> MaterialTheme.colorScheme.outline
}

// ---- Tipografía: Plus Jakarta Sans (licencia OFL) ----
@OptIn(ExperimentalTextApi::class)
private fun jakarta(weight: Int) =
    Font(R.font.jakarta, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

val Jakarta = FontFamily(jakarta(400), jakarta(500), jakarta(600), jakarta(700), jakarta(800))

private val base = Typography()
private fun TextStyle.j(weight: FontWeight, spacing: Float = 0f) =
    copy(fontFamily = Jakarta, fontWeight = weight, letterSpacing = spacing.sp)

private val AppTypography = Typography(
    displayLarge = base.displayLarge.j(FontWeight.ExtraBold, -1.5f),
    displayMedium = base.displayMedium.j(FontWeight.ExtraBold, -1f),
    displaySmall = base.displaySmall.j(FontWeight.Bold, -0.5f),
    headlineLarge = base.headlineLarge.j(FontWeight.ExtraBold, -0.8f),
    headlineMedium = base.headlineMedium.j(FontWeight.ExtraBold, -0.6f),
    headlineSmall = base.headlineSmall.j(FontWeight.Bold, -0.3f),
    titleLarge = base.titleLarge.j(FontWeight.Bold, -0.2f),
    titleMedium = base.titleMedium.j(FontWeight.SemiBold),
    titleSmall = base.titleSmall.j(FontWeight.SemiBold),
    bodyLarge = base.bodyLarge.j(FontWeight.Medium),
    bodyMedium = base.bodyMedium.j(FontWeight.Normal),
    bodySmall = base.bodySmall.j(FontWeight.Normal),
    labelLarge = base.labelLarge.j(FontWeight.SemiBold),
    labelMedium = base.labelMedium.j(FontWeight.Medium),
    labelSmall = base.labelSmall.j(FontWeight.Medium),
)

/** Estilo para montos: números de ancho fijo para que se alineen. */
fun TextStyle.money(): TextStyle = copy(fontFeatureSettings = "tnum, lnum")

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/** ¿La app está en modo oscuro? (según tu elección en Ajustes o, por defecto, la del celular) */
val LocalDarkTheme = androidx.compose.runtime.staticCompositionLocalOf { false }

@Composable
fun FinanzasTheme(mode: String = "system", content: @Composable () -> Unit) {
    val dark = when (mode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalDarkTheme provides dark) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
