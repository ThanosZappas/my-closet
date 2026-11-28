package com.mycloset.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import android.content.res.AssetManager
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

// Palette 1 — Wine
val CoffeeBean = Color(0xFF220802)
val RichMahogany = Color(0xFF250902)
val RichMahogany2 = Color(0xFF38040E)
val BlackCherry = Color(0xFF640D14)
val DarkWine = Color(0xFF800E13)
val Ivory = Color(0xFFF6EEE3)

// Palette 2 — Ocean
val ClassicCrimson = Color(0xFFD7263D)
val PrussianBlue = Color(0xFF02182B)
val DodgerBlue = Color(0xFF0197F6)
val PacificCyan = Color(0xFF448FA3)
val SkyBlueLight = Color(0xFF68C5DB)
val White = Color(0xFFFFFFFF)

@Immutable
data class ClosetColors(
    val isDark: Boolean,
    val background: Color,
    /** Sheets and dialogs. */
    val surface: Color,
    /** Menus and other floating panels. */
    val surfaceHigh: Color,
    val card: Color,
    val cardBorder: Color,
    val primary: Color,
    val onPrimary: Color,
    val selectedBg: Color,
    val selectedFg: Color,
    val selectedBorder: Color,
    val text: Color,
    val text2: Color,
    val text3: Color,
    val line: Color,
    val field: Color,
    val soft: Color,
    val accent: Color,
    val accentSoft: Color,
    val star: Color,
    val starOff: Color,
    val heart: Color,
    val danger: Color,
    val dangerFill: Color,
    val onDangerFill: Color,
    val fab: Color,
    val onFab: Color,
    val navBg: Color,
    val bar: Color,
    val bar2: Color,
    val bar3: Color,
    val track: Color,
    val hero: List<Color>,
    val heroText: Color,
    val heroGlow: Color,
    /** Bottom of photos with text on them. */
    val photoScrim: Color,
    val shadow: Color,
)

val WineColors = ClosetColors(
    isDark = true,
    background = CoffeeBean,
    surface = RichMahogany,
    surfaceHigh = RichMahogany2,
    card = Color(0xFF2B110B), // ivory at 4% over coffee bean
    cardBorder = Ivory.copy(alpha = 0.08f),
    primary = DarkWine,
    onPrimary = Ivory,
    selectedBg = DarkWine,
    selectedFg = Ivory,
    selectedBorder = DarkWine,
    text = Ivory,
    text2 = Ivory.copy(alpha = 0.70f),
    text3 = Ivory.copy(alpha = 0.45f),
    line = Ivory.copy(alpha = 0.11f),
    field = Ivory.copy(alpha = 0.05f),
    soft = Ivory.copy(alpha = 0.07f),
    accent = Ivory,
    accentSoft = Ivory.copy(alpha = 0.08f),
    star = Ivory,
    starOff = Ivory.copy(alpha = 0.22f),
    heart = Ivory,
    danger = Ivory,
    dangerFill = BlackCherry,
    onDangerFill = Ivory,
    fab = DarkWine,
    onFab = Ivory,
    navBg = RichMahogany2.copy(alpha = 0.97f),
    bar = DarkWine,
    bar2 = BlackCherry,
    bar3 = RichMahogany2,
    track = Ivory.copy(alpha = 0.08f),
    hero = listOf(DarkWine, BlackCherry, RichMahogany2, RichMahogany),
    heroText = Ivory,
    heroGlow = Ivory.copy(alpha = 0.16f),
    photoScrim = CoffeeBean.copy(alpha = 0.88f),
    shadow = Color.Black,
)

val OceanColors = ClosetColors(
    isDark = false,
    background = Color(0xFFF6FBFD), // sky blue at 6% over white
    surface = White,
    surfaceHigh = White,
    card = White,
    cardBorder = PrussianBlue.copy(alpha = 0.07f),
    primary = PrussianBlue,
    onPrimary = White,
    selectedBg = DodgerBlue.copy(alpha = 0.11f),
    selectedFg = PrussianBlue,
    selectedBorder = DodgerBlue,
    text = PrussianBlue,
    text2 = PrussianBlue.copy(alpha = 0.64f),
    text3 = PrussianBlue.copy(alpha = 0.44f),
    line = PrussianBlue.copy(alpha = 0.09f),
    field = White,
    soft = PrussianBlue.copy(alpha = 0.05f),
    accent = DodgerBlue,
    accentSoft = DodgerBlue.copy(alpha = 0.10f),
    star = ClassicCrimson,
    starOff = PrussianBlue.copy(alpha = 0.15f),
    heart = ClassicCrimson,
    danger = ClassicCrimson,
    dangerFill = ClassicCrimson,
    onDangerFill = White,
    fab = DodgerBlue,
    onFab = White,
    navBg = White.copy(alpha = 0.97f),
    bar = DodgerBlue,
    bar2 = SkyBlueLight,
    bar3 = PacificCyan,
    track = PrussianBlue.copy(alpha = 0.06f),
    hero = listOf(PrussianBlue, Color(0xFF0B4A78), DodgerBlue),
    heroText = White,
    heroGlow = SkyBlueLight.copy(alpha = 0.55f),
    photoScrim = PrussianBlue.copy(alpha = 0.88f),
    shadow = PrussianBlue,
)

/**
 * Both fonts are variable (one file, every weight). They're loaded from assets because
 * Android only applies the weight axis reliably to asset fonts; from res/font every weight
 * rendered as the file's default (thin) instance.
 */
object Fonts {
    lateinit var serif: FontFamily
        private set
    lateinit var sans: FontFamily
        private set

    @OptIn(ExperimentalTextApi::class)
    fun init(assets: AssetManager) {
        fun family(path: String, vararg weights: Int) = FontFamily(
            weights.map { w ->
                Font(path, assets, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
            },
        )
        serif = family("fonts/noto_serif_display.ttf", 400, 500, 600)
        sans = family("fonts/manrope.ttf", 400, 500, 600, 700, 800)
    }
}

val Serif: FontFamily get() = Fonts.serif
val Sans: FontFamily get() = Fonts.sans

object ClosetType {
    val display = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Medium, fontSize = 34.sp, lineHeight = 40.sp, letterSpacing = (-0.4).sp)
    val title = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Medium, fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.3).sp)
    val headline = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Medium, fontSize = 22.sp, lineHeight = 28.sp)
    val section = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Medium, fontSize = 19.sp, lineHeight = 24.sp)
    val bigNumber = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Medium, fontSize = 44.sp, lineHeight = 44.sp, letterSpacing = (-1).sp)
    val number = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Medium, fontSize = 28.sp, lineHeight = 30.sp, letterSpacing = (-0.5).sp)
    val body = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 21.sp)
    val bodyStrong = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 20.sp)
    val cardTitle = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, lineHeight = 18.sp, letterSpacing = (-0.1).sp)
    val label = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, lineHeight = 16.sp)
    val caption = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp, lineHeight = 15.sp)
    val eyebrow = TextStyle(fontFamily = Sans, fontWeight = FontWeight.ExtraBold, fontSize = 10.5.sp, lineHeight = 14.sp, letterSpacing = 0.15.em)
    val button = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Bold, fontSize = 14.5.sp, lineHeight = 18.sp, letterSpacing = 0.1.sp)
    val navLabel = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Bold, fontSize = 10.sp, lineHeight = 12.sp)
}

private val LocalClosetColors = staticCompositionLocalOf { WineColors }

object ClosetTheme {
    val colors: ClosetColors
        @Composable get() = LocalClosetColors.current
    val type = ClosetType
}

@Composable
fun MyClosetTheme(colors: ClosetColors, content: @Composable () -> Unit) {
    val scheme = if (colors.isDark) {
        darkColorScheme(
            primary = colors.primary, onPrimary = colors.onPrimary,
            primaryContainer = colors.surfaceHigh, onPrimaryContainer = colors.text,
            secondary = colors.bar2, onSecondary = colors.text,
            secondaryContainer = colors.primary, onSecondaryContainer = colors.onPrimary,
            tertiary = colors.accent,
            background = colors.background, onBackground = colors.text,
            surface = colors.surface, onSurface = colors.text,
            surfaceVariant = colors.surfaceHigh, onSurfaceVariant = colors.text2,
            surfaceContainerLowest = colors.background, surfaceContainerLow = colors.surface,
            surfaceContainer = colors.surface, surfaceContainerHigh = colors.surfaceHigh,
            surfaceContainerHighest = colors.surfaceHigh,
            inverseSurface = colors.text, inverseOnSurface = colors.background, inversePrimary = colors.primary,
            outline = colors.line, outlineVariant = colors.line,
            error = colors.danger, onError = colors.background, scrim = Color.Black,
        )
    } else {
        lightColorScheme(
            primary = colors.primary, onPrimary = colors.onPrimary,
            primaryContainer = colors.selectedBg, onPrimaryContainer = colors.text,
            secondary = colors.accent, onSecondary = White,
            secondaryContainer = colors.selectedBg, onSecondaryContainer = colors.text,
            tertiary = colors.accent,
            background = colors.background, onBackground = colors.text,
            surface = colors.surface, onSurface = colors.text,
            surfaceVariant = colors.background, onSurfaceVariant = colors.text2,
            surfaceContainerLowest = White, surfaceContainerLow = White,
            surfaceContainer = White, surfaceContainerHigh = White, surfaceContainerHighest = colors.background,
            inverseSurface = colors.text, inverseOnSurface = White, inversePrimary = SkyBlueLight,
            outline = colors.line, outlineVariant = colors.line,
            error = colors.danger, onError = White, scrim = Color.Black,
        )
    }
    val type = Typography().let { t ->
        Typography(
            displayLarge = t.displayLarge.copy(fontFamily = Serif),
            displayMedium = t.displayMedium.copy(fontFamily = Serif),
            displaySmall = t.displaySmall.copy(fontFamily = Serif),
            headlineLarge = t.headlineLarge.copy(fontFamily = Serif),
            headlineMedium = t.headlineMedium.copy(fontFamily = Serif),
            headlineSmall = ClosetType.headline,
            titleLarge = ClosetType.section,
            titleMedium = t.titleMedium.copy(fontFamily = Sans, fontWeight = FontWeight.Bold),
            titleSmall = t.titleSmall.copy(fontFamily = Sans, fontWeight = FontWeight.Bold),
            bodyLarge = t.bodyLarge.copy(fontFamily = Sans, fontWeight = FontWeight.Medium),
            bodyMedium = t.bodyMedium.copy(fontFamily = Sans, fontWeight = FontWeight.Medium),
            bodySmall = t.bodySmall.copy(fontFamily = Sans, fontWeight = FontWeight.Medium),
            labelLarge = t.labelLarge.copy(fontFamily = Sans, fontWeight = FontWeight.Bold),
            labelMedium = t.labelMedium.copy(fontFamily = Sans, fontWeight = FontWeight.Bold),
            labelSmall = t.labelSmall.copy(fontFamily = Sans, fontWeight = FontWeight.Bold),
        )
    }
    CompositionLocalProvider(LocalClosetColors provides colors) {
        MaterialTheme(colorScheme = scheme, typography = type, content = content)
    }
}
