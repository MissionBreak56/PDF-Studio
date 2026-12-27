package com.sammyi57.pdftools

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// PDF Studio uses a clear blue accent, deep navy for primary ink and pale blue-grey for secondary surfaces.
// The app is locked to a navy-tinted dark background and a softer blue accent.
object Brand {
  val tangerine = Color(0xFF2563EB)
  val cherry = Color(0xFF0F172A)
  val cool = Color(0xFFE2E8F0)
}

@Immutable
data class Palette(
  val bg: Color, // screen background
  val surface: Color, // grouped lists, inputs, dialogs
  val sunken: Color, // tiles behind artwork, pressed rows, search, segmented track
  val page: Color, // paper inside illustrations
  val ink: Color, // text and primary buttons
  val sub: Color,
  val faint: Color,
  val line: Color,
  val lineStrong: Color,
  val accent: Color,
  val accentSoft: Color,
  val accentInk: Color,
  val onAccent: Color, // text and icons on an accent fill (chips, the open tab, accent buttons)
  val quiet: Color, // the quiet second surface: the Recent card, words on the hero
  val onQuiet: Color,
  val onInk: Color, // text on primary buttons
  val hero: List<Color>, // the loud surface: base, middle, glow
  val panel: Color, // the floating tab bar's glass
  val onPanel: Color,
  val onPanelSub: Color,
  val dark: Boolean,
)

val LightPalette = Palette(
  bg = Color(0xFFF8FAFC), surface = Color(0xFFFFFFFF), sunken = Color(0xFFEFF6FF), page = Color(0xFFFFFFFF),
  ink = Brand.cherry, sub = Color(0xFF64748B), faint = Color(0xFF94A3B8), line = Color(0xFFE2E8F0),
  lineStrong = Color(0xFFCBD5E1), accent = Brand.tangerine, accentSoft = Color(0xFFDBEAFE), accentInk = Color(0xFF1D4ED8),
  onAccent = Color(0xFFFFFFFF), quiet = Brand.cool, onQuiet = Brand.cherry, onInk = Color(0xFFFFFFFF),
  hero = listOf(Brand.cherry, Color(0xFF1D4ED8), Brand.tangerine),
  panel = Brand.cherry, onPanel = Color(0xFFFFFFFF), onPanelSub = Color(0xFFB6C5D9),
  dark = false,
)

// Dark mode uses navy surfaces and a lighter blue accent for readable contrast.
val DarkPalette = Palette(
  bg = Color(0xFF0B1220), surface = Color(0xFF111C2E), sunken = Color(0xFF1B2A41), page = Color(0xFF23334D),
  ink = Color(0xFFF1F5F9), sub = Color(0xFFADBBD0), faint = Color(0xFF71839D), line = Color(0xFF26364E),
  lineStrong = Color(0xFF3A4C66), accent = Color(0xFF60A5FA), accentSoft = Color(0xFF1E3A5F), accentInk = Color(0xFFBFDBFE),
  onAccent = Brand.cherry, quiet = Color(0xFF263A59), onQuiet = Color(0xFFDBEAFE), onInk = Color(0xFF0B1220),
  hero = listOf(Color(0xFF0B1220), Color(0xFF1D4ED8), Color(0xFF60A5FA)),
  panel = Color(0xFF111C2E), onPanel = Color(0xFFF1F5F9), onPanelSub = Color(0xFFADBBD0),
  dark = true,
)

/** The palette as a full Material 3 scheme, so stock components (sheets, switches, menus, selection) match the app. */
fun Palette.scheme(): ColorScheme = (if (dark) darkColorScheme() else lightColorScheme()).copy(
  primary = accent, onPrimary = onAccent, primaryContainer = accentSoft, onPrimaryContainer = accentInk,
  inversePrimary = accentInk,
  secondary = ink, onSecondary = onInk, secondaryContainer = sunken, onSecondaryContainer = ink,
  tertiary = accentInk, onTertiary = onInk, tertiaryContainer = quiet, onTertiaryContainer = onQuiet,
  background = bg, onBackground = ink, surface = bg, onSurface = ink, surfaceVariant = sunken, onSurfaceVariant = sub,
  surfaceTint = accent, surfaceBright = surface, surfaceDim = sunken,
  surfaceContainerLowest = surface, surfaceContainerLow = surface, surfaceContainer = surface,
  surfaceContainerHigh = surface, surfaceContainerHighest = sunken,
  inverseSurface = panel, inverseOnSurface = onPanel,
  outline = faint, outlineVariant = line, scrim = Color.Black,
)

// The scanner keeps its dark camera-style surface and uses the same blue brand accent.
object ScanUi {
  val bg = Color(0xFF0B1220)
  val panel = Color(0xFF111C2E)
  val raised = Color(0xFF22334D)
  val text = Color(0xFFF1F5F9)
  val dim = Color(0xFFADBBD0)
  val line = Color(0xFF26364E)
  val accent = Brand.tangerine
  val accentSoft = Color(0x382563EB)
  val onAccent = Color(0xFFFFFFFF)
  val scrim = Color(0x99000000)
}

val LocalPalette = staticCompositionLocalOf { DarkPalette }

/** The active palette. */
val c: Palette @Composable get() = LocalPalette.current

// Poppins throughout. It runs tall, so line heights are ~1.3x to keep accents and descenders unclipped.
val Poppins = FontFamily(
  Font(R.font.poppins_regular, FontWeight.Normal),
  Font(R.font.poppins_medium, FontWeight.Medium),
  Font(R.font.poppins_semibold, FontWeight.SemiBold),
)

object Type {
  private fun s(size: Float, weight: FontWeight, line: Float? = null, spacing: Float = 0f) = TextStyle(
    fontFamily = Poppins, fontWeight = weight, fontSize = size.sp,
    lineHeight = (line ?: (size * 1.32f)).sp, letterSpacing = spacing.sp,
  )
  val largeTitle = s(32f, FontWeight.SemiBold, 42f, -0.5f)
  val title = s(25f, FontWeight.SemiBold, 33f, -0.3f)
  val hero = s(25f, FontWeight.SemiBold, 33f, -0.4f)
  val body = s(15f, FontWeight.Normal, 22f)
  val small = s(13f, FontWeight.Normal, 19f)
  val item = s(15f, FontWeight.Medium)
  val label = s(13f, FontWeight.SemiBold)
  val button = s(15f, FontWeight.SemiBold)
  val num = s(12.5f, FontWeight.Medium)
  val med = s(13.5f, FontWeight.Medium)
  val bold = s(14f, FontWeight.SemiBold)
  val big = s(26f, FontWeight.SemiBold, 32f, -0.6f) // the reference's big numbers: sizes and counts
  val caption = s(11.5f, FontWeight.Medium, 16f, 1.4f) // uppercase section labels, spaced out
}

// Deliberately not one radius for everything: small things are tighter.
object Radius {
  val tile = 10.dp
  val control = 12.dp
  val group = 16.dp
  val card = 22.dp
  val hero = 30.dp
}

// Material's type roles in Poppins, so stock components (menus, sheets, snackbars) use the app's type.
val MaterialType = Typography().run {
  fun TextStyle.p() = copy(fontFamily = Poppins)
  Typography(
    displayLarge.p(), displayMedium.p(), displaySmall.p(),
    headlineLarge = Type.largeTitle, headlineMedium = Type.title, headlineSmall = headlineSmall.p(),
    titleLarge = titleLarge.p(), titleMedium = Type.item, titleSmall = Type.bold,
    bodyLarge = Type.body, bodyMedium = Type.small, bodySmall = Type.small.copy(fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = Type.button, labelMedium = Type.label, labelSmall = Type.num,
  )
}

val MaterialShape = Shapes(
  extraSmall = RoundedCornerShape(6.dp), small = RoundedCornerShape(Radius.tile), medium = RoundedCornerShape(Radius.control),
  large = RoundedCornerShape(Radius.group), extraLarge = RoundedCornerShape(Radius.card),
)
