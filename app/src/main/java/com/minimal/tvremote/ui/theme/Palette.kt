package com.minimal.tvremote.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.minimal.tvremote.data.ColorStyle
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin

/**
 * Builds Material-style tonal palettes from a hue. "Tone" is CIELAB L* (0 =
 * black, 100 = white), the same lightness scale Material's HCT uses. Hue and
 * chroma come from OKLab, which (unlike CIELAB) keeps blues blue as they get
 * lighter. Chroma is reduced automatically until the colour fits in sRGB.
 */
object Palette {

    /** A palette preset the user can pick. [seed] null means "use the wallpaper". */
    data class Preset(val id: String, val name: String, val seed: Color?)

    val presets = listOf(
        Preset("blue", "Blue", Color(0xFF0B57D0)),
        Preset("indigo", "Indigo", Color(0xFF3F51B5)),
        Preset("purple", "Purple", Color(0xFF7B1FA2)),
        Preset("pink", "Pink", Color(0xFFD81B60)),
        Preset("red", "Red", Color(0xFFD32F2F)),
        Preset("orange", "Orange", Color(0xFFF4511E)),
        Preset("amber", "Amber", Color(0xFFFFB300)),
        Preset("green", "Green", Color(0xFF2E7D32)),
        Preset("teal", "Teal", Color(0xFF00897B)),
        Preset("graphite", "Graphite", Color(0xFF5F6368)),
    )

    fun hueOf(color: Color): Float {
        val (_, a, b) = toOklab(color)
        return ((Math.toDegrees(atan2(b, a)) + 360.0) % 360.0).toFloat()
    }

    fun tone(hue: Float, chroma: Double, tone: Double): Color {
        if (tone >= 99.9) return Color.White
        if (tone <= 0.1) return Color.Black
        val h = Math.toRadians(hue.toDouble())
        // OKLab lightness that gives this L* tone (exact for greys, very close for colours).
        val y = if (tone > 8.0) ((tone + 16.0) / 116.0).pow(3) else tone / 903.2963
        val l = cbrt(y)
        // Keep light tones (containers, backgrounds) pastel, as Material does.
        val lightTaper = if (tone > 70.0) (1.0 - (tone - 70.0) / 50.0).coerceAtLeast(0.35) else 1.0
        val target = chroma * OK_CHROMA_SCALE * lightTaper
        // Find the most chromatic in-gamut colour at this tone, up to the requested chroma.
        fromOklab(l, target * cos(h), target * sin(h))?.let { return it }
        var lo = 0.0
        var hi = target
        var best = fromOklab(l, 0.0, 0.0) ?: Color.Gray
        repeat(18) {
            val mid = (lo + hi) / 2
            val c = fromOklab(l, mid * cos(h), mid * sin(h))
            if (c != null) { best = c; lo = mid } else hi = mid
        }
        return best
    }

    private class Chromas(val primary: Double, val secondary: Double, val tertiary: Double, val neutral: Double, val neutralVariant: Double)

    private fun chromas(style: ColorStyle, graphite: Boolean) = when {
        graphite -> Chromas(6.0, 4.0, 8.0, 2.0, 3.0)
        style == ColorStyle.VIBRANT -> Chromas(90.0, 34.0, 52.0, 7.0, 12.0)
        style == ColorStyle.MUTED -> Chromas(24.0, 10.0, 16.0, 3.0, 6.0)
        else -> Chromas(52.0, 18.0, 32.0, 5.0, 9.0)
    }

    fun scheme(hue: Float, dark: Boolean, style: ColorStyle, graphite: Boolean = false): ColorScheme {
        val c = chromas(style, graphite)
        val tertiaryHue = (hue + 60f) % 360f
        fun p(t: Double) = tone(hue, c.primary, t)
        fun s(t: Double) = tone(hue, c.secondary, t)
        fun t(t: Double) = tone(tertiaryHue, c.tertiary, t)
        fun n(t: Double) = tone(hue, c.neutral, t)
        fun nv(t: Double) = tone(hue, c.neutralVariant, t)
        return if (!dark) {
            lightColorScheme(
                primary = p(40.0), onPrimary = Color.White, primaryContainer = p(90.0), onPrimaryContainer = p(10.0),
                inversePrimary = p(80.0),
                secondary = s(40.0), onSecondary = Color.White, secondaryContainer = s(90.0), onSecondaryContainer = s(10.0),
                tertiary = t(40.0), onTertiary = Color.White, tertiaryContainer = t(90.0), onTertiaryContainer = t(10.0),
                background = n(98.0), onBackground = n(10.0), surface = n(98.0), onSurface = n(10.0),
                surfaceVariant = nv(90.0), onSurfaceVariant = nv(30.0), surfaceTint = p(40.0),
                inverseSurface = n(20.0), inverseOnSurface = n(95.0),
                error = Color(0xFFB3261E), onError = Color.White, errorContainer = Color(0xFFF9DEDC), onErrorContainer = Color(0xFF410E0B),
                outline = nv(50.0), outlineVariant = nv(80.0), scrim = Color.Black,
                surfaceBright = n(98.0), surfaceDim = n(87.0),
                surfaceContainerLowest = Color.White, surfaceContainerLow = n(96.0), surfaceContainer = n(94.0),
                surfaceContainerHigh = n(92.0), surfaceContainerHighest = n(90.0),
            )
        } else {
            darkColorScheme(
                primary = p(80.0), onPrimary = p(20.0), primaryContainer = p(30.0), onPrimaryContainer = p(90.0),
                inversePrimary = p(40.0),
                secondary = s(80.0), onSecondary = s(20.0), secondaryContainer = s(30.0), onSecondaryContainer = s(90.0),
                tertiary = t(80.0), onTertiary = t(20.0), tertiaryContainer = t(30.0), onTertiaryContainer = t(90.0),
                background = n(6.0), onBackground = n(90.0), surface = n(6.0), onSurface = n(90.0),
                surfaceVariant = nv(30.0), onSurfaceVariant = nv(80.0), surfaceTint = p(80.0),
                inverseSurface = n(90.0), inverseOnSurface = n(20.0),
                error = Color(0xFFF2B8B5), onError = Color(0xFF601410), errorContainer = Color(0xFF8C1D18), onErrorContainer = Color(0xFFF9DEDC),
                outline = nv(60.0), outlineVariant = nv(30.0), scrim = Color.Black,
                surfaceBright = n(24.0), surfaceDim = n(6.0),
                surfaceContainerLowest = n(4.0), surfaceContainerLow = n(10.0), surfaceContainer = n(12.0),
                surfaceContainerHigh = n(17.0), surfaceContainerHighest = n(22.0),
            )
        }
    }

    /** Chroma settings below are in CIELAB-like units; OKLab chroma is ~1/400 of that. */
    private const val OK_CHROMA_SCALE = 0.0026

    // --- sRGB <-> OKLab ------------------------------------------------------

    private fun lin(v: Float): Double = if (v <= 0.04045f) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)

    private fun toOklab(color: Color): Triple<Double, Double, Double> {
        val r = lin(color.red); val g = lin(color.green); val b = lin(color.blue)
        val l = cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b)
        val m = cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b)
        val s = cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b)
        return Triple(
            0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s,
            1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s,
            0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s,
        )
    }

    private fun fromOklab(lightness: Double, a: Double, b: Double): Color? {
        val l = (lightness + 0.3963377774 * a + 0.2158037573 * b).pow(3)
        val m = (lightness - 0.1055613458 * a - 0.0638541728 * b).pow(3)
        val s = (lightness - 0.0894841775 * a - 1.2914855480 * b).pow(3)
        val rl = 4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s
        val gl = -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s
        val bl = -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s
        val eps = 0.0005
        if (rl < -eps || gl < -eps || bl < -eps || rl > 1 + eps || gl > 1 + eps || bl > 1 + eps) return null
        fun gam(v: Double): Float {
            val c = v.coerceIn(0.0, 1.0)
            return (if (c <= 0.0031308) 12.92 * c else 1.055 * c.pow(1 / 2.4) - 0.055).toFloat()
        }
        return Color(gam(rl), gam(gl), gam(bl))
    }

    // --- sRGB <-> CIELAB (D65), kept for reference ---------------------------

    private fun toLab(color: Color): Triple<Double, Double, Double> {
        fun lin(v: Float): Double = if (v <= 0.04045f) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        val r = lin(color.red); val g = lin(color.green); val b = lin(color.blue)
        val x = (0.4124564 * r + 0.3575761 * g + 0.1804375 * b) / 0.95047
        val y = 0.2126729 * r + 0.7151522 * g + 0.0721750 * b
        val z = (0.0193339 * r + 0.1191920 * g + 0.9503041 * b) / 1.08883
        fun f(t: Double) = if (t > 216.0 / 24389.0) cbrt(t) else (24389.0 / 27.0 * t + 16.0) / 116.0
        val fx = f(x); val fy = f(y); val fz = f(z)
        return Triple(116 * fy - 16, 500 * (fx - fy), 200 * (fy - fz))
    }

    private fun fromLab(l: Double, a: Double, b: Double): Color? {
        val fy = (l + 16) / 116
        val fx = fy + a / 500
        val fz = fy - b / 200
        fun inv(t: Double) = if (t * t * t > 216.0 / 24389.0) t * t * t else (116 * t - 16) / (24389.0 / 27.0)
        val x = 0.95047 * inv(fx); val y = inv(fy); val z = 1.08883 * inv(fz)
        val rl = 3.2404542 * x - 1.5371385 * y - 0.4985314 * z
        val gl = -0.9692660 * x + 1.8760108 * y + 0.0415560 * z
        val bl = 0.0556434 * x - 0.2040259 * y + 1.0572252 * z
        val eps = 0.0005
        if (rl < -eps || gl < -eps || bl < -eps || rl > 1 + eps || gl > 1 + eps || bl > 1 + eps) return null
        fun gam(v: Double): Float {
            val c = v.coerceIn(0.0, 1.0)
            return (if (c <= 0.0031308) 12.92 * c else 1.055 * c.pow(1 / 2.4) - 0.055).toFloat()
        }
        return Color(gam(rl), gam(gl), gam(bl))
    }

    @Suppress("unused")
    private fun chromaOf(color: Color): Double = toLab(color).let { hypot(it.second, it.third) }
}
