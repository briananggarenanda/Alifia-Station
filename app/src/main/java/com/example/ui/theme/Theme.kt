package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class AppThemeStyle(
    val id: String,
    val label: String,
    val subtitle: String,
    val isDark: Boolean,
    val previewPrimary: Color,
    val previewSecondary: Color,
    val previewBg: Color
) {
    MINIMALIS(
        id = "minimalis",
        label = "Minimalist UI",
        subtitle = "Bersih, banyak ruang kosong, tipografi tegas, minim dekorasi",
        isDark = false,
        previewPrimary = MinPrimary,
        previewSecondary = MinTertiary,
        previewBg = MinBg
    ),
    RENTAL_NEON(
        id = "rental_neon",
        label = "Rental Neon",
        subtitle = "Gelap modern dengan aksen cyan & magenta",
        isDark = true,
        previewPrimary = NeonPrimary,
        previewSecondary = NeonSecondary,
        previewBg = NeonBg
    ),
    KASIR_BIRU(
        id = "kasir_biru",
        label = "Kasir Biru",
        subtitle = "Terang tegas bernuansa biru kasir",
        isDark = false,
        previewPrimary = BiruPrimary,
        previewSecondary = BiruSecondary,
        previewBg = BiruBg
    ),
    WARUNG_HANGAT(
        id = "warung_hangat",
        label = "Warung Hangat",
        subtitle = "Krem hangat bernuansa terakota dan kayu kopi",
        isDark = false,
        previewPrimary = HangatPrimary,
        previewSecondary = HangatSecondary,
        previewBg = HangatBg
    );

    companion object {
        fun fromId(id: String?): AppThemeStyle =
            entries.firstOrNull { it.id == id } ?: MINIMALIS
    }
}

@Immutable
data class AlifiaExtraColors(
    val success: Color,
    val warning: Color,
    val danger: Color,
    val glowPrimary: Color,
    val glowSecondary: Color,
    val cardBorder: Color,
    val activeMonitorBorder: Color,
    val chartTrack: Color,
    val isNeon: Boolean,
    val isMinimal: Boolean
)

val LocalAlifiaColors = staticCompositionLocalOf {
    AlifiaExtraColors(
        success = MinSuccess,
        warning = MinWarning,
        danger = MinError,
        glowPrimary = MinPrimary,
        glowSecondary = MinTertiary,
        cardBorder = MinOutline,
        activeMonitorBorder = MinPrimary,
        chartTrack = MinSurfaceHighest,
        isNeon = false,
        isMinimal = true
    )
}

private val MinimalisScheme = lightColorScheme(
    primary = MinPrimary,
    onPrimary = MinOnPrimary,
    primaryContainer = MinPrimaryContainer,
    onPrimaryContainer = MinOnPrimaryContainer,
    secondary = MinSecondary,
    onSecondary = MinOnSecondary,
    secondaryContainer = MinSecondaryContainer,
    onSecondaryContainer = MinOnSecondaryContainer,
    tertiary = MinTertiary,
    onTertiary = MinOnTertiary,
    background = MinBg,
    onBackground = MinOnBg,
    surface = MinSurface,
    onSurface = MinOnBg,
    surfaceVariant = MinSurfaceHigh,
    onSurfaceVariant = MinOnSurfaceVariant,
    surfaceContainerLowest = MinSurface,
    surfaceContainerLow = MinSurface,
    surfaceContainer = MinSurfaceHigh,
    surfaceContainerHigh = MinSurfaceHighest,
    outline = MinOutline,
    outlineVariant = MinOutlineSubtle,
    error = MinError,
    onError = Color.White
)

private val RentalNeonScheme = darkColorScheme(
    primary = NeonPrimary,
    onPrimary = NeonOnPrimary,
    primaryContainer = NeonPrimaryContainer,
    onPrimaryContainer = NeonOnPrimaryContainer,
    secondary = NeonSecondary,
    onSecondary = NeonOnSecondary,
    secondaryContainer = NeonSecondaryContainer,
    onSecondaryContainer = NeonOnSecondaryContainer,
    tertiary = NeonTertiary,
    onTertiary = NeonOnTertiary,
    background = NeonBg,
    onBackground = NeonOnBg,
    surface = NeonSurface,
    onSurface = NeonOnBg,
    surfaceVariant = NeonSurfaceHigh,
    onSurfaceVariant = NeonOnSurfaceVariant,
    surfaceContainerLowest = NeonBg,
    surfaceContainerLow = NeonSurface,
    surfaceContainer = NeonSurfaceHigh,
    surfaceContainerHigh = NeonSurfaceHighest,
    outline = NeonOutline,
    outlineVariant = Color(0xFF1B2740),
    error = NeonError,
    onError = Color.White
)

private val KasirBiruScheme = lightColorScheme(
    primary = BiruPrimary,
    onPrimary = BiruOnPrimary,
    primaryContainer = BiruPrimaryContainer,
    onPrimaryContainer = BiruOnPrimaryContainer,
    secondary = BiruSecondary,
    onSecondary = BiruOnSecondary,
    secondaryContainer = BiruSecondaryContainer,
    onSecondaryContainer = BiruOnSecondaryContainer,
    tertiary = BiruTertiary,
    onTertiary = BiruOnTertiary,
    background = BiruBg,
    onBackground = BiruOnBg,
    surface = BiruSurface,
    onSurface = BiruOnBg,
    surfaceVariant = BiruSurfaceHigh,
    onSurfaceVariant = BiruOnSurfaceVariant,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = BiruSurface,
    surfaceContainer = BiruSurfaceHigh,
    surfaceContainerHigh = BiruSurfaceHighest,
    outline = BiruOutline,
    outlineVariant = Color(0xFFE2E8F0),
    error = BiruError,
    onError = Color.White
)

private val WarungHangatScheme = lightColorScheme(
    primary = HangatPrimary,
    onPrimary = HangatOnPrimary,
    primaryContainer = HangatPrimaryContainer,
    onPrimaryContainer = HangatOnPrimaryContainer,
    secondary = HangatSecondary,
    onSecondary = HangatOnSecondary,
    secondaryContainer = HangatSecondaryContainer,
    onSecondaryContainer = HangatOnSecondaryContainer,
    tertiary = HangatTertiary,
    onTertiary = HangatOnTertiary,
    background = HangatBg,
    onBackground = HangatOnBg,
    surface = HangatSurface,
    onSurface = HangatOnBg,
    surfaceVariant = HangatSurfaceHigh,
    onSurfaceVariant = HangatOnSurfaceVariant,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = HangatSurface,
    surfaceContainer = HangatSurfaceHigh,
    surfaceContainerHigh = HangatSurfaceHighest,
    outline = HangatOutline,
    outlineVariant = Color(0xFFECE0D1),
    error = HangatError,
    onError = Color.White
)

val AlifiaShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AlifiaStationTheme(
    themeStyle: AppThemeStyle = AppThemeStyle.MINIMALIS,
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeStyle) {
        AppThemeStyle.MINIMALIS -> MinimalisScheme
        AppThemeStyle.RENTAL_NEON -> RentalNeonScheme
        AppThemeStyle.KASIR_BIRU -> KasirBiruScheme
        AppThemeStyle.WARUNG_HANGAT -> WarungHangatScheme
    }

    val extraColors = when (themeStyle) {
        AppThemeStyle.MINIMALIS -> AlifiaExtraColors(
            success = MinSuccess,
            warning = MinWarning,
            danger = MinError,
            glowPrimary = MinPrimary,
            glowSecondary = MinTertiary,
            cardBorder = MinOutline,
            activeMonitorBorder = MinPrimary,
            chartTrack = MinSurfaceHighest,
            isNeon = false,
            isMinimal = true
        )
        AppThemeStyle.RENTAL_NEON -> AlifiaExtraColors(
            success = NeonSuccess,
            warning = NeonWarning,
            danger = NeonError,
            glowPrimary = NeonPrimary,
            glowSecondary = NeonSecondary,
            cardBorder = NeonOutline,
            activeMonitorBorder = NeonPrimary,
            chartTrack = NeonSurfaceHighest,
            isNeon = true,
            isMinimal = false
        )
        AppThemeStyle.KASIR_BIRU -> AlifiaExtraColors(
            success = BiruSuccess,
            warning = BiruWarning,
            danger = BiruError,
            glowPrimary = BiruPrimary,
            glowSecondary = BiruSecondary,
            cardBorder = BiruOutline,
            activeMonitorBorder = BiruPrimary,
            chartTrack = BiruSurfaceHighest,
            isNeon = false,
            isMinimal = false
        )
        AppThemeStyle.WARUNG_HANGAT -> AlifiaExtraColors(
            success = HangatSuccess,
            warning = HangatWarning,
            danger = HangatError,
            glowPrimary = HangatPrimary,
            glowSecondary = HangatSecondary,
            cardBorder = HangatOutline,
            activeMonitorBorder = HangatPrimary,
            chartTrack = HangatSurfaceHighest,
            isNeon = false,
            isMinimal = false
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !themeStyle.isDark
                controller.isAppearanceLightNavigationBars = !themeStyle.isDark
            }
        }
    }

    CompositionLocalProvider(LocalAlifiaColors provides extraColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AlifiaShapes,
            content = content
        )
    }
}
