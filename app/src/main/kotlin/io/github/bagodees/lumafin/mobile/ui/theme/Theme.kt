package io.github.bagodees.lumafin.mobile.ui.theme

import androidx.annotation.StringRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import io.github.bagodees.lumafin.mobile.R

/** The accent color setting (TV issue #90), the same five as the TV app. */
enum class AccentColor(@StringRes val nameRes: Int, val color: Color) {
	LUMAFIN(R.string.accent_lumafin, Color(0xFF39CEF3)),
	VIOLET(R.string.accent_violet, Color(0xFFB9A4FF)),
	MINT(R.string.accent_mint, Color(0xFF4FE0B0)),
	AMBER(R.string.accent_amber, Color(0xFFFFC857)),
	ROSE(R.string.accent_rose, Color(0xFFFF8FC8)),
}

/**
 * The same palette as the TV app, so both apps look like one brand. The backgrounds, panels and grey
 * text take the hue of the chosen [AccentColor], keeping their darkness, so the whole app follows it; with
 * LumaFin cyan they're the original navy.
 */
object LumaFinColors {
	val Cyan = Color(0xFF39CEF3)
	val Purple = Color(0xFFB9A4FF)
	val Selected = Color(0xFF302448)
	val Text = Color(0xFFF2F5FF)

	/** The chosen accent; Compose redraws when it changes. Set from the signed-in user's setting. */
	var accent by mutableStateOf(AccentColor.LUMAFIN)
	val Accent: Color get() = accent.color

	val Background: Color get() = tinted(0xFF080D1C)
	val Surface: Color get() = tinted(0xFF101A2D)
	val Raised: Color get() = tinted(0xFF1B2A45)
	val SecondaryText: Color get() = tinted(0xFFB6C3DC)
	val Muted: Color get() = tinted(0xFF9BAFD0)
	/** Progress fill: LumaFin's blue beside cyan, otherwise the accent itself. */
	val Blue: Color get() = if (Accent == Cyan) Color(0xFF679BFF) else Accent
	/** Text on [Selected]: purple, or cyan when the accent is already purple so selected and accent differ. */
	val SelectedText: Color get() = if (Accent == Purple) Cyan else Purple

	/** [navy] with the accent's hue, keeping its saturation and lightness. */
	private fun tinted(navy: Long): Color {
		if (Accent == Cyan) return Color(navy)
		val (_, saturation, lightness) = hsl(Color(navy))
		// Back to whole 8-bit channels, like the TV app's colors
		return Color(Color.hsl(hsl(Accent)[0], saturation, lightness).toArgb())
	}

	private fun hsl(color: Color): FloatArray {
		val max = maxOf(color.red, color.green, color.blue)
		val min = minOf(color.red, color.green, color.blue)
		val lightness = (max + min) / 2
		if (max == min) return floatArrayOf(0f, 0f, lightness)
		val delta = max - min
		val saturation = delta / (1 - kotlin.math.abs(2 * lightness - 1))
		val hue = when (max) {
			color.red -> ((color.green - color.blue) / delta).mod(6f)
			color.green -> (color.blue - color.red) / delta + 2
			else -> (color.red - color.green) / delta + 4
		} * 60
		return floatArrayOf(hue, saturation.coerceIn(0f, 1f), lightness)
	}
}

private fun colors() = darkColorScheme(
	primary = LumaFinColors.Accent,
	onPrimary = LumaFinColors.Background,
	primaryContainer = LumaFinColors.Raised,
	onPrimaryContainer = LumaFinColors.Accent,
	secondary = LumaFinColors.SelectedText,
	onSecondary = LumaFinColors.Background,
	secondaryContainer = LumaFinColors.Raised,
	onSecondaryContainer = LumaFinColors.Accent,
	tertiary = LumaFinColors.Accent,
	onTertiary = LumaFinColors.Background,
	background = LumaFinColors.Background,
	onBackground = LumaFinColors.Text,
	surface = LumaFinColors.Background,
	onSurface = LumaFinColors.Text,
	surfaceVariant = LumaFinColors.Raised,
	onSurfaceVariant = LumaFinColors.SecondaryText,
	surfaceContainerLowest = LumaFinColors.Background,
	surfaceContainerLow = LumaFinColors.Surface,
	surfaceContainer = LumaFinColors.Surface,
	surfaceContainerHigh = LumaFinColors.Raised,
	surfaceContainerHighest = LumaFinColors.Raised,
	outline = LumaFinColors.Muted,
	outlineVariant = LumaFinColors.Raised,
)

@Composable
fun LumaFinTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = colors(), content = content)
