package com.motionix.studio.core.designsystem

import android.content.Context
import android.graphics.Typeface
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.motionix.studio.core.storage.MotionixThemeId
import java.util.concurrent.ConcurrentHashMap

@Immutable
data class MotionixExtendedTokens(
    val themeId: MotionixThemeId,
    val accentGlow: Color,
    val cardBorder: Color,
    val cardBorderWidth: Dp,
    val cardRadius: Dp,
    val isGlassSurface: Boolean,
    val uppercaseHeadlines: Boolean,
    val previewSurroundColor: Color,
    val trackVideoColor: Color,
    val trackOverlayColor: Color,
    val trackAudioColor: Color,
    val trackTextColor: Color,
    val trackAdjustmentColor: Color,
    val keyframeCyan: Color,
    val fontFamily: FontFamily
)

val LocalMotionixTokens = staticCompositionLocalOf {
    MotionixExtendedTokens(
        themeId = MotionixThemeId.STUDIO_NEUTRAL,
        accentGlow = Color(0xFF4F8CFF),
        cardBorder = Color(0xFF2D313B),
        cardBorderWidth = 1.dp,
        cardRadius = 14.dp,
        isGlassSurface = false,
        uppercaseHeadlines = false,
        previewSurroundColor = Color(0xFF0D0D0F),
        trackVideoColor = Color(0xFF2E4A7D),
        trackOverlayColor = Color(0xFF5B3B8C),
        trackAudioColor = Color(0xFF1E6B52),
        trackTextColor = Color(0xFF9A5A1E),
        trackAdjustmentColor = Color(0xFF83385A),
        keyframeCyan = Color(0xFF22D3EE),
        fontFamily = FontFamily.SansSerif
    )
}

object MotionixFontCache {
    private val cache = ConcurrentHashMap<String, FontFamily>()

    fun loadFontFamily(context: Context, assetName: String): FontFamily {
        return cache.getOrPut(assetName) {
            runCatching {
                val tf = Typeface.createFromAsset(context.assets, "fonts/$assetName")
                FontFamily(tf)
            }.getOrElse { FontFamily.SansSerif }
        }
    }
}

data class ThemeBundleSpec(
    val colorScheme: ColorScheme,
    val cardBorder: Color,
    val cardBorderWidth: Dp,
    val cardRadius: Dp,
    val accentGlow: Color,
    val isGlassSurface: Boolean = false,
    val uppercaseHeadlines: Boolean = false,
    val trackVideo: Color = Color(0xFF2E4A7D),
    val trackOverlay: Color = Color(0xFF5B3B8C),
    val trackAudio: Color = Color(0xFF1E6B52),
    val trackText: Color = Color(0xFF9A5A1E),
    val trackAdjustment: Color = Color(0xFF83385A)
)

object MotionixThemeCatalog {
    fun specFor(themeId: MotionixThemeId): ThemeBundleSpec = when (themeId) {
        MotionixThemeId.STUDIO_NEUTRAL -> ThemeBundleSpec(
            colorScheme = darkColorScheme(
                primary = Color(0xFF4F8CFF),
                onPrimary = Color(0xFFFFFFFF),
                secondary = Color(0xFF22D3EE),
                tertiary = Color(0xFFA78BFA),
                background = Color(0xFF121316),
                onBackground = Color(0xFFF3F4F6),
                surface = Color(0xFF1B1D22),
                onSurface = Color(0xFFF3F4F6),
                surfaceVariant = Color(0xFF252830),
                onSurfaceVariant = Color(0xFF9CA3AF),
                outline = Color(0xFF323642),
                error = Color(0xFFF43F5E)
            ),
            cardBorder = Color(0xFF2C303A),
            cardBorderWidth = 1.dp,
            cardRadius = 14.dp,
            accentGlow = Color(0xFF4F8CFF)
        )

        MotionixThemeId.CYBERPUNK_NEON -> ThemeBundleSpec(
            colorScheme = darkColorScheme(
                primary = Color(0xFF00F0FF),
                onPrimary = Color(0xFF050811),
                secondary = Color(0xFFFF007F),
                onSecondary = Color(0xFFFFFFFF),
                tertiary = Color(0xFFFCEE0A),
                background = Color(0xFF070812),
                onBackground = Color(0xFFEAFBFF),
                surface = Color(0xFF0E1224),
                onSurface = Color(0xFFEAFBFF),
                surfaceVariant = Color(0xFF171C36),
                onSurfaceVariant = Color(0xFF7DD3FC),
                outline = Color(0xFF00F0FF),
                error = Color(0xFFFF2A55)
            ),
            cardBorder = Color(0xAA00F0FF),
            cardBorderWidth = 1.5.dp,
            cardRadius = 4.dp,
            accentGlow = Color(0xFFFF007F),
            uppercaseHeadlines = true,
            trackVideo = Color(0xFF007799),
            trackOverlay = Color(0xFF9E0059),
            trackAudio = Color(0xFF008F6B),
            trackText = Color(0xFFB59B00),
            trackAdjustment = Color(0xFF6B21A8)
        )

        MotionixThemeId.AMOLED_PURE -> ThemeBundleSpec(
            colorScheme = darkColorScheme(
                primary = Color(0xFF5B95FF),
                onPrimary = Color(0xFFFFFFFF),
                secondary = Color(0xFF22D3EE),
                background = Color(0xFF000000),
                onBackground = Color(0xFFFFFFFF),
                surface = Color(0xFF0A0B0D),
                onSurface = Color(0xFFF8FAFC),
                surfaceVariant = Color(0xFF14161A),
                onSurfaceVariant = Color(0xFF94A3B8),
                outline = Color(0xFF23262E),
                error = Color(0xFFFB7185)
            ),
            cardBorder = Color(0xFF1E222B),
            cardBorderWidth = 1.dp,
            cardRadius = 16.dp,
            accentGlow = Color(0xFF5B95FF)
        )

        MotionixThemeId.STUDIO_LIGHT -> ThemeBundleSpec(
            colorScheme = lightColorScheme(
                primary = Color(0xFF2563EB),
                onPrimary = Color(0xFFFFFFFF),
                secondary = Color(0xFF0891B2),
                tertiary = Color(0xFF7C3AED),
                background = Color(0xFFF4F5F7),
                onBackground = Color(0xFF0F172A),
                surface = Color(0xFFFFFFFF),
                onSurface = Color(0xFF0F172A),
                surfaceVariant = Color(0xFFE7EAF0),
                onSurfaceVariant = Color(0xFF475569),
                outline = Color(0xFFCBD5E1),
                error = Color(0xFFDC2626)
            ),
            cardBorder = Color(0xFFDDE2EC),
            cardBorderWidth = 1.dp,
            cardRadius = 14.dp,
            accentGlow = Color(0xFF2563EB),
            trackVideo = Color(0xFF3B82F6),
            trackOverlay = Color(0xFF8B5CF6),
            trackAudio = Color(0xFF10B981),
            trackText = Color(0xFFF59E0B),
            trackAdjustment = Color(0xFFEC4899)
        )

        MotionixThemeId.LIQUID_GLASS -> ThemeBundleSpec(
            colorScheme = darkColorScheme(
                primary = Color(0xFF60A5FA),
                onPrimary = Color(0xFF051329),
                secondary = Color(0xFF38BDF8),
                tertiary = Color(0xFFC084FC),
                background = Color(0xFF080D1B),
                onBackground = Color(0xFFF1F5F9),
                surface = Color(0xCC131C33),
                onSurface = Color(0xFFF8FAFC),
                surfaceVariant = Color(0xCC1E2947),
                onSurfaceVariant = Color(0xFFBAE6FD),
                outline = Color(0x6693C5FD),
                error = Color(0xFFF87171)
            ),
            cardBorder = Color(0x6693C5FD),
            cardBorderWidth = 1.dp,
            cardRadius = 24.dp,
            accentGlow = Color(0xFF38BDF8),
            isGlassSurface = true
        )

        MotionixThemeId.HOLOGRAPHIC_3D -> ThemeBundleSpec(
            colorScheme = darkColorScheme(
                primary = Color(0xFFA855F7),
                onPrimary = Color(0xFFFFFFFF),
                secondary = Color(0xFF2DD4BF),
                tertiary = Color(0xFFF472B6),
                background = Color(0xFF0D0B18),
                onBackground = Color(0xFFF5F3FF),
                surface = Color(0xFF161329),
                onSurface = Color(0xFFF5F3FF),
                surfaceVariant = Color(0xFF221D3D),
                onSurfaceVariant = Color(0xFFD8B4FE),
                outline = Color(0x88A855F7),
                error = Color(0xFFFB7185)
            ),
            cardBorder = Color(0x882DD4BF),
            cardBorderWidth = 1.25.dp,
            cardRadius = 18.dp,
            accentGlow = Color(0xFFA855F7),
            isGlassSurface = true
        )

        MotionixThemeId.SYNTHWAVE_RETRO -> ThemeBundleSpec(
            colorScheme = darkColorScheme(
                primary = Color(0xFFFF6AC1),
                onPrimary = Color(0xFF1A0524),
                secondary = Color(0xFFFFB86C),
                tertiary = Color(0xFF8BE9FD),
                background = Color(0xFF140924),
                onBackground = Color(0xFFFFF1FA),
                surface = Color(0xFF200E38),
                onSurface = Color(0xFFFFF1FA),
                surfaceVariant = Color(0xFF2D164E),
                onSurfaceVariant = Color(0xFFF9A8D4),
                outline = Color(0xFFFF6AC1),
                error = Color(0xFFFF5555)
            ),
            cardBorder = Color(0xAAFF6AC1),
            cardBorderWidth = 1.25.dp,
            cardRadius = 10.dp,
            accentGlow = Color(0xFFFFB86C),
            uppercaseHeadlines = true
        )

        MotionixThemeId.NEON_ARCADE -> ThemeBundleSpec(
            colorScheme = darkColorScheme(
                primary = Color(0xFF39FF14),
                onPrimary = Color(0xFF041402),
                secondary = Color(0xFFFFE600),
                tertiary = Color(0xFFFF3366),
                background = Color(0xFF090B0E),
                onBackground = Color(0xFFE9FFE5),
                surface = Color(0xFF12161D),
                onSurface = Color(0xFFE9FFE5),
                surfaceVariant = Color(0xFF1B212C),
                onSurfaceVariant = Color(0xFF86EFAC),
                outline = Color(0xFF39FF14),
                error = Color(0xFFFF3366)
            ),
            cardBorder = Color(0xFF39FF14),
            cardBorderWidth = 2.dp,
            cardRadius = 0.dp,
            accentGlow = Color(0xFF39FF14),
            uppercaseHeadlines = true
        )

        MotionixThemeId.PAPER_INK -> ThemeBundleSpec(
            colorScheme = lightColorScheme(
                primary = Color(0xFF1E293B),
                onPrimary = Color(0xFFFDFBF7),
                secondary = Color(0xFFB45309),
                tertiary = Color(0xFF7F1D1D),
                background = Color(0xFFF7F3EB),
                onBackground = Color(0xFF1C1917),
                surface = Color(0xFFFFFDF9),
                onSurface = Color(0xFF1C1917),
                surfaceVariant = Color(0xFFEDE7DC),
                onSurfaceVariant = Color(0xFF57534E),
                outline = Color(0xFFD6CEC0),
                error = Color(0xFFB91C1C)
            ),
            cardBorder = Color(0xFFD6CEC0),
            cardBorderWidth = 1.dp,
            cardRadius = 6.dp,
            accentGlow = Color(0xFFB45309)
        )

        MotionixThemeId.CINEMA_GOLD -> ThemeBundleSpec(
            colorScheme = darkColorScheme(
                primary = Color(0xFFE5B84B),
                onPrimary = Color(0xFF1A1405),
                secondary = Color(0xFFF5D78E),
                tertiary = Color(0xFFCA8A04),
                background = Color(0xFF0E0C09),
                onBackground = Color(0xFFFAF5E8),
                surface = Color(0xFF17140E),
                onSurface = Color(0xFFFAF5E8),
                surfaceVariant = Color(0xFF241E15),
                onSurfaceVariant = Color(0xFFD4C5A1),
                outline = Color(0xFF856B2D),
                error = Color(0xFFEF4444)
            ),
            cardBorder = Color(0x88E5B84B),
            cardBorderWidth = 1.dp,
            cardRadius = 12.dp,
            accentGlow = Color(0xFFE5B84B),
            uppercaseHeadlines = true
        )

        MotionixThemeId.EMERALD_PRO -> ThemeBundleSpec(
            colorScheme = darkColorScheme(
                primary = Color(0xFF10B981),
                onPrimary = Color(0xFF022016),
                secondary = Color(0xFF34D399),
                tertiary = Color(0xFF14B8A6),
                background = Color(0xFF08120F),
                onBackground = Color(0xFFECFDF5),
                surface = Color(0xFF0F1F1A),
                onSurface = Color(0xFFECFDF5),
                surfaceVariant = Color(0xFF172E26),
                onSurfaceVariant = Color(0xFFA7F3D0),
                outline = Color(0xFF1E4D3D),
                error = Color(0xFFF43F5E)
            ),
            cardBorder = Color(0xFF1F5140),
            cardBorderWidth = 1.dp,
            cardRadius = 16.dp,
            accentGlow = Color(0xFF10B981)
        )

        MotionixThemeId.SUNSET_FILM -> ThemeBundleSpec(
            colorScheme = darkColorScheme(
                primary = Color(0xFFFF7849),
                onPrimary = Color(0xFF1F0B04),
                secondary = Color(0xFFFFB347),
                tertiary = Color(0xFFFB7185),
                background = Color(0xFF150E0C),
                onBackground = Color(0xFFFFF4EE),
                surface = Color(0xFF211613),
                onSurface = Color(0xFFFFF4EE),
                surfaceVariant = Color(0xFF30201B),
                onSurfaceVariant = Color(0xFFFDBA74),
                outline = Color(0xFF5C3A2E),
                error = Color(0xFFEF4444)
            ),
            cardBorder = Color(0x88FF7849),
            cardBorderWidth = 1.dp,
            cardRadius = 14.dp,
            accentGlow = Color(0xFFFF7849)
        )

        MotionixThemeId.ARCTIC_SLATE -> ThemeBundleSpec(
            colorScheme = lightColorScheme(
                primary = Color(0xFF0284C7),
                onPrimary = Color(0xFFFFFFFF),
                secondary = Color(0xFF0EA5E9),
                tertiary = Color(0xFF6366F1),
                background = Color(0xFFECF4FA),
                onBackground = Color(0xFF0C1E2E),
                surface = Color(0xFFF8FCFF),
                onSurface = Color(0xFF0C1E2E),
                surfaceVariant = Color(0xFFD9EAF5),
                onSurfaceVariant = Color(0xFF3B5A73),
                outline = Color(0xFFBAE0F5),
                error = Color(0xFFE11D48)
            ),
            cardBorder = Color(0xFFBAE0F5),
            cardBorderWidth = 1.dp,
            cardRadius = 20.dp,
            accentGlow = Color(0xFF0EA5E9)
        )

        MotionixThemeId.LAVENDER_STUDIO -> ThemeBundleSpec(
            colorScheme = lightColorScheme(
                primary = Color(0xFF7C3AED),
                onPrimary = Color(0xFFFFFFFF),
                secondary = Color(0xFFEC4899),
                tertiary = Color(0xFF8B5CF6),
                background = Color(0xFFF5F2FC),
                onBackground = Color(0xFF1F1635),
                surface = Color(0xFFFFFFFF),
                onSurface = Color(0xFF1F1635),
                surfaceVariant = Color(0xFFEAE2FA),
                onSurfaceVariant = Color(0xFF5B4B8A),
                outline = Color(0xFFD5C4F7),
                error = Color(0xFFE11D48)
            ),
            cardBorder = Color(0xFFD5C4F7),
            cardBorderWidth = 1.dp,
            cardRadius = 22.dp,
            accentGlow = Color(0xFF8B5CF6)
        )

        MotionixThemeId.CRIMSON_DIRECTOR -> ThemeBundleSpec(
            colorScheme = darkColorScheme(
                primary = Color(0xFFEF233C),
                onPrimary = Color(0xFFFFFFFF),
                secondary = Color(0xFFFF758F),
                tertiary = Color(0xFFEDF2F4),
                background = Color(0xFF0E0F13),
                onBackground = Color(0xFFEDF2F4),
                surface = Color(0xFF171920),
                onSurface = Color(0xFFEDF2F4),
                surfaceVariant = Color(0xFF232630),
                onSurfaceVariant = Color(0xFF8D99AE),
                outline = Color(0xFF6E1A26),
                error = Color(0xFFFF4D6D)
            ),
            cardBorder = Color(0xAAEF233C),
            cardBorderWidth = 1.2.dp,
            cardRadius = 6.dp,
            accentGlow = Color(0xFFEF233C)
        )
    }
}

@Composable
fun MotionixTheme(
    themeId: MotionixThemeId = MotionixThemeId.STUDIO_NEUTRAL,
    keepPreviewNeutral: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val spec = remember(themeId) { MotionixThemeCatalog.specFor(themeId) }
    val fontFamily = remember(themeId) { MotionixFontCache.loadFontFamily(context, themeId.fontAsset) }

    val baseBodyScale = if (themeId == MotionixThemeId.NEON_ARCADE) 0.84f else 1f
    val typography = remember(fontFamily, baseBodyScale) {
        Typography(
            headlineLarge = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = (26 * baseBodyScale).sp, lineHeight = (32 * baseBodyScale).sp),
            headlineMedium = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.Bold, fontSize = (21 * baseBodyScale).sp, lineHeight = (27 * baseBodyScale).sp),
            titleLarge = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = (18 * baseBodyScale).sp, lineHeight = (24 * baseBodyScale).sp),
            titleMedium = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.SemiBold, fontSize = (15 * baseBodyScale).sp, lineHeight = (21 * baseBodyScale).sp),
            bodyLarge = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.Normal, fontSize = (14 * baseBodyScale).sp, lineHeight = (20 * baseBodyScale).sp),
            bodyMedium = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.Normal, fontSize = (13 * baseBodyScale).sp, lineHeight = (18 * baseBodyScale).sp),
            labelLarge = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.Medium, fontSize = (13 * baseBodyScale).sp, lineHeight = (16 * baseBodyScale).sp),
            labelSmall = TextStyle(fontFamily = fontFamily, fontWeight = FontWeight.Medium, fontSize = (10.5f * baseBodyScale).sp, lineHeight = (14 * baseBodyScale).sp)
        )
    }

    val shapes = remember(spec.cardRadius) {
        Shapes(
            small = RoundedCornerShape((spec.cardRadius.value * 0.6f).dp),
            medium = RoundedCornerShape(spec.cardRadius),
            large = RoundedCornerShape((spec.cardRadius.value * 1.25f).dp)
        )
    }

    val previewBg = if (keepPreviewNeutral) Color(0xFF0D0D0F) else spec.colorScheme.background

    val extended = remember(themeId, spec, fontFamily, previewBg) {
        MotionixExtendedTokens(
            themeId = themeId,
            accentGlow = spec.accentGlow,
            cardBorder = spec.cardBorder,
            cardBorderWidth = spec.cardBorderWidth,
            cardRadius = spec.cardRadius,
            isGlassSurface = spec.isGlassSurface,
            uppercaseHeadlines = spec.uppercaseHeadlines,
            previewSurroundColor = previewBg,
            trackVideoColor = spec.trackVideo,
            trackOverlayColor = spec.trackOverlay,
            trackAudioColor = spec.trackAudio,
            trackTextColor = spec.trackText,
            trackAdjustmentColor = spec.trackAdjustment,
            keyframeCyan = Color(0xFF22D3EE),
            fontFamily = fontFamily
        )
    }

    CompositionLocalProvider(LocalMotionixTokens provides extended) {
        MaterialTheme(
            colorScheme = spec.colorScheme,
            typography = typography,
            shapes = shapes,
            content = content
        )
    }
}
