package com.nh.hoopscoach.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import kotlin.math.max
import kotlin.math.min

/**
 * Hoops Dynasty design tokens.
 * A quiet neutral base (cool paper in light, graphite in dark) with one accent
 * taken from the school you coach, so the app wears your team's colors.
 */
@Immutable
data class Palette(
    val dark: Boolean,
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val ink: Color,
    val sub: Color,
    val faint: Color,
    val line: Color,
    val accent: Color,
    val onAccent: Color,
    val accentSoft: Color,
    val good: Color,
    val bad: Color,
    val warn: Color,
    val gold: Color,
    /** Big feature cards: the accent in light mode, a deep school color with white text in dark mode. */
    val hero: Color,
    val onHero: Color,
)

private val LightBase = Palette(
    dark = false,
    bg = Color(0xFFEEF2F7), surface = Color(0xFFFFFFFF), surface2 = Color(0xFFF4F7FB),
    ink = Color(0xFF0E1525), sub = Color(0xFF526078), faint = Color(0xFF8C9AB0), line = Color(0xFFD8E0EC),
    accent = Color(0xFF1D4ED8), onAccent = Color.White, accentSoft = Color(0xFFE3ECFD),
    good = Color(0xFF15803D), bad = Color(0xFFDC2626), warn = Color(0xFFB45309), gold = Color(0xFFB7791F),
    hero = Color(0xFF1D4ED8), onHero = Color.White,
)

private val DarkBase = Palette(
    dark = true,
    bg = Color(0xFF070B14), surface = Color(0xFF0F1624), surface2 = Color(0xFF172136),
    ink = Color(0xFFF3F6FC), sub = Color(0xFF94A3B8), faint = Color(0xFF60708A), line = Color(0xFF23304A),
    accent = Color(0xFF4F8BFF), onAccent = Color(0xFF070B14), accentSoft = Color(0xFF162544),
    good = Color(0xFF34D399), bad = Color(0xFFF87171), warn = Color(0xFFFBBF24), gold = Color(0xFFFACC15),
    hero = Color(0xFF1D3E8F), onHero = Color.White,
)

/** Sleek neutral obsidian & warm-orange desktop palette for the PC dashboard UI. */
private val DesktopDarkBase = Palette(
    dark = true,
    bg = Color(0xFF141517), surface = Color(0xFF1C1E22), surface2 = Color(0xFF24272D),
    ink = Color(0xFFF2F3F5), sub = Color(0xFF969CA6), faint = Color(0xFF666C76), line = Color(0xFF2A2D34),
    accent = Color(0xFFE87E35), onAccent = Color(0xFF141517), accentSoft = Color(0xFF2E2017),
    good = Color(0xFF34D399), bad = Color(0xFFE55555), warn = Color(0xFFF59E0B), gold = Color(0xFFEAB308),
    hero = Color(0xFF262930), onHero = Color(0xFFF2F3F5),
)

val LocalPalette = staticCompositionLocalOf { LightBase }

/** Shorthand used across screens: `P.ink`, `P.accent`… */
val P: Palette @Composable get() = LocalPalette.current

// ---------- color math ----------

fun contrast(a: Color, b: Color): Float {
    val la = a.luminance() + 0.05f
    val lb = b.luminance() + 0.05f
    return max(la, lb) / min(la, lb)
}

fun mix(a: Color, b: Color, t: Float): Color = Color(
    red = a.red + (b.red - a.red) * t,
    green = a.green + (b.green - a.green) * t,
    blue = a.blue + (b.blue - a.blue) * t,
    alpha = 1f,
)

fun saturation(c: Color): Float {
    val mx = max(c.red, max(c.green, c.blue))
    val mn = min(c.red, min(c.green, c.blue))
    return if (mx == 0f) 0f else (mx - mn) / mx
}

/** Black or white, whichever reads better on [bg]. */
fun onColor(bg: Color): Color = if (contrast(bg, Color.White) >= contrast(bg, Color(0xFF11141B))) Color.White else Color(0xFF11141B)

/** Turns a school's colors into an accent that reads well on the current background. */
fun accentFrom(primary: Color, secondary: Color, dark: Boolean): Color {
    var c = if (saturation(primary) < 0.18f && saturation(secondary) >= 0.3f) secondary else primary
    if (saturation(c) < 0.12f) c = if (dark) Color(0xFF6E95FF) else Color(0xFF2456E5)
    val surface = if (dark) DarkBase.surface else LightBase.surface
    val target = if (dark) Color.White else Color.Black
    var t = 0f
    var out = c
    while (contrast(out, surface) < 3.6f && t < 0.9f) {
        t += 0.06f
        out = mix(c, target, t)
    }
    return out
}

/** A school color deep enough to carry white text, for feature cards in dark mode. */
fun heroFrom(primary: Color, secondary: Color): Color {
    var c = if (saturation(primary) < 0.18f && saturation(secondary) >= 0.3f) secondary else primary
    if (saturation(c) < 0.12f) c = Color(0xFF2A4BB8)
    var out = c
    var t = 0f
    while (contrast(out, Color.White) < 4.5f && t < 0.9f) {
        t += 0.06f
        out = mix(c, Color.Black, t)
    }
    return out
}

fun palette(dark: Boolean, primary: Color?, secondary: Color?): Palette {
    if (dark && com.nh.hoopscoach.isDesktop) {
        val hero = if (primary != null) mix(DesktopDarkBase.surface, heroFrom(primary, secondary ?: primary), 0.52f) else DesktopDarkBase.hero
        return DesktopDarkBase.copy(hero = hero, onHero = Color.White)
    }
    val base = if (dark) DarkBase else LightBase
    if (primary == null) return base
    val accent = accentFrom(primary, secondary ?: primary, dark)
    return base.copy(
        accent = accent,
        onAccent = onColor(accent),
        accentSoft = mix(base.surface, accent, if (dark) 0.2f else 0.12f),
        hero = if (dark) heroFrom(primary, secondary ?: primary) else accent,
        onHero = if (dark) Color.White else onColor(accent),
    )
}


/**
 * Magazine paper: glossy white stock, deep black type, and the school's color as the spot color, the same in
 * light and dark mode (a magazine is printed). Used by the season previews.
 */
fun paperPalette(primary: Color?, secondary: Color?): Palette {
    // Glossy white stock, like a sports weekly.
    val surface = Color(0xFFFFFFFF)
    val accent = primary?.let { accentFrom(it, secondary ?: it, false) } ?: Color(0xFFC8102E)
    return Palette(
        dark = false,
        bg = Color(0xFFFFFFFF), surface = surface, surface2 = Color(0xFFF0F0EE),
        ink = Color(0xFF0D0D0F), sub = Color(0xFF4C4C52), faint = Color(0xFF8E8E95), line = Color(0xFFDCDCD8),
        accent = accent, onAccent = onColor(accent), accentSoft = mix(surface, accent, 0.14f),
        good = Color(0xFF1E7a3A), bad = Color(0xFFB42318), warn = Color(0xFF9A5B0B), gold = Color(0xFF9C6B12),
        // Feature boxes print black with white type, the way a sports weekly sets its sidebars.
        hero = Color(0xFF111114), onHero = Color.White,
    )
}

/** Inside a printed page (the previews): cards lie flat on the paper and body copy is set in a serif. */
val LocalPrint = androidx.compose.runtime.staticCompositionLocalOf { false }

/** Body copy: the app's sans, or a book serif on a printed page. */
val bodyCopy: TextStyle @Composable get() = if (LocalPrint.current) T.body.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Serif, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp) else T.body

// ---------- type ----------

/** Condensed arena-style face for scores, ratings and titles. */
val Display = com.nh.hoopscoach.hoopsDisplayFont()

/** Clean geometric sans for everything you read. */
val Body = com.nh.hoopscoach.hoopsBodyFont()

object T {
    val hero = TextStyle(fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 40.sp, lineHeight = 40.sp, letterSpacing = 0.3.sp)
    val title = TextStyle(fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 32.sp, lineHeight = 34.sp, letterSpacing = 0.4.sp)
    val h2 = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 26.sp, letterSpacing = 0.3.sp)
    val num = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 28.sp)
    val numSm = TextStyle(fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 19.sp, lineHeight = 20.sp)
    val head = TextStyle(fontFamily = Body, fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 22.sp)
    val bodyB = TextStyle(fontFamily = Body, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp)
    val body = TextStyle(fontFamily = Body, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 21.sp)
    val small = TextStyle(fontFamily = Body, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 17.sp)
    val label = TextStyle(fontFamily = Body, fontWeight = FontWeight.Bold, fontSize = 11.sp, lineHeight = 13.sp, letterSpacing = 1.1.sp)
}

/** Forces light or dark regardless of the system (null follows the system). Used by the screen renders. */
@Volatile var forceDarkTheme: Boolean? = null

/** User-chosen appearance override (System / Dark / Light), persisted beside the saves. */
object ThemePref {
    enum class Mode(val label: String) { SYSTEM("System"), DARK("Dark"), LIGHT("Light") }

    private var loaded = false
    var mode by androidx.compose.runtime.mutableStateOf(Mode.SYSTEM)
        private set

    fun load() {
        if (loaded) return
        loaded = true
        runCatching {
            val f = java.io.File(com.nh.hoopscoach.PlatformContext.filesDir, "ui-prefs.txt")
            if (f.isFile) {
                val v = f.readText().trim()
                Mode.entries.firstOrNull { it.name.equals(v, true) }?.let { mode = it }
            } else if (com.nh.hoopscoach.isDesktop) {
                mode = Mode.DARK
            }
        }
    }

    fun set(next: Mode) {
        mode = next
        loaded = true
        runCatching {
            val f = java.io.File(com.nh.hoopscoach.PlatformContext.filesDir, "ui-prefs.txt")
            f.writeText(next.name)
        }
    }

    fun cycle(currentlyDark: Boolean) {
        set(if (currentlyDark) Mode.LIGHT else Mode.DARK)
    }
}

@Composable
fun HoopsTheme(primary: Color? = null, secondary: Color? = null, content: @Composable () -> Unit) {
    ThemePref.load()
    val dark = forceDarkTheme ?: when (ThemePref.mode) {
        ThemePref.Mode.DARK -> true
        ThemePref.Mode.LIGHT -> false
        ThemePref.Mode.SYSTEM -> isSystemInDarkTheme()
    }
    val p = remember(dark, primary, secondary) { palette(dark, primary, secondary) }
    val scheme = if (dark) darkColorScheme(
        primary = p.accent, onPrimary = p.onAccent, background = p.bg, surface = p.surface, onSurface = p.ink,
        onBackground = p.ink, surfaceVariant = p.surface2, onSurfaceVariant = p.sub, outline = p.line,
        surfaceContainer = p.surface, surfaceContainerHigh = p.surface2, surfaceContainerLow = p.surface, error = p.bad,
    ) else lightColorScheme(
        primary = p.accent, onPrimary = p.onAccent, background = p.bg, surface = p.surface, onSurface = p.ink,
        onBackground = p.ink, surfaceVariant = p.surface2, onSurfaceVariant = p.sub, outline = p.line,
        surfaceContainer = p.surface, surfaceContainerHigh = p.surface2, surfaceContainerLow = p.surface, error = p.bad,
    )
    CompositionLocalProvider(LocalPalette provides p) {
        MaterialTheme(colorScheme = scheme, typography = Typography(bodyLarge = T.body.copy(color = p.ink), bodyMedium = T.body.copy(color = p.ink)), content = content)
    }
}

/** Ratings as the screens show them: a pro league's on a 2K-style scale (the app sets this), college ratings as they are. */
val LocalRatingScale = androidx.compose.runtime.staticCompositionLocalOf<(Int) -> Int> { { it } }

/** [v] as the screens show it (see [LocalRatingScale]). */
@Composable
fun shown(v: Int): Int = LocalRatingScale.current(v)

/** Tier color for a 0-99 rating. */
@Composable
fun tier(v: Int): Color {
    val d = P.dark
    return when {
        v >= 85 -> if (d) Color(0xFF34D399) else Color(0xFF059669)
        v >= 75 -> if (d) Color(0xFF60A5FA) else Color(0xFF2563EB)
        v >= 65 -> if (d) Color(0xFFFBBF24) else Color(0xFFB45309)
        else -> if (d) Color(0xFFF87171) else Color(0xFFC2410C)
    }
}
