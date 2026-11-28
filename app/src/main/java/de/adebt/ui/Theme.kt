package de.adebt.ui

import android.text.TextUtils
import android.view.View
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import de.adebt.NfcController
import de.adebt.appLocale

val LocalNfc = staticCompositionLocalOf<NfcController?> { null }

private val Light = lightColorScheme(
    primary = Color(0xFF2F6BFF), onPrimary = Color.White,
    primaryContainer = Color(0xFFE3EBFF), onPrimaryContainer = Color(0xFF0A2A80),
    secondaryContainer = Color(0xFFE8EDF8), onSecondaryContainer = Color(0xFF1C2B4A),
    background = Color(0xFFF5F7FB), surface = Color(0xFFF5F7FB),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFFFFFFF), surfaceContainerHigh = Color(0xFFECEFF6),
    surfaceContainerHighest = Color(0xFFE4E8F1),
    onSurface = Color(0xFF12151C), onSurfaceVariant = Color(0xFF667085),
    outline = Color(0xFFB8C0CF), outlineVariant = Color(0xFFE4E7EE),
    error = Color(0xFFE5484D), tertiary = Color(0xFF12B886),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF6E97FF), onPrimary = Color(0xFF00174D),
    primaryContainer = Color(0xFF1B2C57), onPrimaryContainer = Color(0xFFDCE5FF),
    secondaryContainer = Color(0xFF1E2636), onSecondaryContainer = Color(0xFFD6DEEF),
    background = Color(0xFF0C0F14), surface = Color(0xFF0C0F14),
    surfaceContainerLowest = Color(0xFF10141B), surfaceContainerLow = Color(0xFF151A23),
    surfaceContainer = Color(0xFF181E28), surfaceContainerHigh = Color(0xFF1F2632),
    surfaceContainerHighest = Color(0xFF283040),
    onSurface = Color(0xFFE8EBF2), onSurfaceVariant = Color(0xFF98A2B3),
    outline = Color(0xFF4A5468), outlineVariant = Color(0xFF242B38),
    error = Color(0xFFFF6B6B), tertiary = Color(0xFF38D9A9),
)

private val PersonColors = listOf(
    Color(0xFF2F6BFF), Color(0xFF00B4D8), Color(0xFF7C5CFF), Color(0xFF3A86FF),
    Color(0xFF4CC9F0), Color(0xFF5E60CE), Color(0xFF1D4ED8), Color(0xFF48BFE3),
)

fun personColor(id: Long): Color = PersonColors[(id % PersonColors.size).toInt()]

@Composable
fun AdebtTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val base = Typography()
    val typo = base.copy(
        displaySmall = base.displaySmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-1).sp),
        headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
        headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    )
    // Follow the chosen app language for right-to-left layouts (Arabic, Urdu), not only the system's.
    val dir = if (TextUtils.getLayoutDirectionFromLocale(appLocale()) == View.LAYOUT_DIRECTION_RTL) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(LocalLayoutDirection provides dir) {
        MaterialTheme(colorScheme = if (dark) Dark else Light, typography = typo, content = content)
    }
}

val TextStyle.tabular get() = copy(fontFeatureSettings = "tnum")
