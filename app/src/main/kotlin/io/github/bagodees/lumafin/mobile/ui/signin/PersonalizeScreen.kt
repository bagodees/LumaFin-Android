package io.github.bagodees.lumafin.mobile.ui.signin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.bagodees.lumafin.mobile.LumaFinApplication
import io.github.bagodees.lumafin.mobile.R
import io.github.bagodees.lumafin.mobile.ui.common.coversBelow
import io.github.bagodees.lumafin.mobile.ui.theme.AccentSwatches
import io.github.bagodees.lumafin.mobile.ui.theme.LumaFinColors

/**
 * Step 4, "Make it yours" (TV #88): optional choices with Skip first, then a short tour. The phone has no
 * Home style to choose, so it offers the accent color and the settings a new viewer is most likely to
 * want; everything is in Settings too, which can open this again.
 */
@Composable
fun PersonalizeScreen(application: LumaFinApplication, request: PersonalizeRequest) {
	val settings = application.settings
	val userId = application.sessions.session.value?.userId
	var autoplay by remember { mutableStateOf(settings.autoplayNext) }
	var wifiOnly by remember { mutableStateOf(settings.downloadWifiOnly) }
	var touring by remember { mutableStateOf(false) }
	val close = application.setup::closePersonalize
	BackHandler(onBack = close)

	if (touring) return Tour(onClose = close)
	Box(Modifier.fillMaxSize().coversBelow().background(MaterialTheme.colorScheme.background).safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
		Column(
			Modifier.widthIn(max = 480.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 32.dp),
			horizontalAlignment = Alignment.CenterHorizontally,
		) {
			if (request.guided) Text(
				stringResource(R.string.first_run_step, FirstRunSetup.STEP_PERSONALIZE, FirstRunSetup.STEP_COUNT),
				style = MaterialTheme.typography.labelLarge,
				fontWeight = FontWeight.SemiBold,
				color = LumaFinColors.Accent,
				modifier = Modifier.padding(bottom = 4.dp),
			)
			Text(stringResource(R.string.first_run_personalize_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
			Text(
				stringResource(R.string.first_run_personalize_intro),
				style = MaterialTheme.typography.bodyMedium,
				color = MaterialTheme.colorScheme.onSurfaceVariant,
				textAlign = TextAlign.Center,
				modifier = Modifier.padding(top = 8.dp, bottom = 24.dp),
			)
			Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(LumaFinColors.Surface).padding(horizontal = 20.dp, vertical = 12.dp)) {
				// The accent tints the whole page as soon as a swatch is tapped
				if (userId != null) {
					Text(stringResource(R.string.settings_accent), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
					AccentSwatches(LumaFinColors.accent, Modifier.padding(top = 4.dp, bottom = 8.dp)) {
						settings.setAccent(userId, it); LumaFinColors.accent = it
					}
				}
				Choice(stringResource(R.string.settings_autoplay), stringResource(R.string.settings_autoplay_description), autoplay) {
					autoplay = it; settings.autoplayNext = it
				}
				Choice(stringResource(R.string.settings_download_wifi_only), stringResource(R.string.settings_download_wifi_only_description), wifiOnly) {
					wifiOnly = it; settings.downloadWifiOnly = it
				}
			}
			Spacer(Modifier.height(24.dp))
			// Skip comes first: nothing here is needed to start watching
			Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
				OutlinedButton(onClick = close, modifier = Modifier.weight(1f).height(48.dp)) { Text(stringResource(R.string.first_run_skip)) }
				Button(onClick = { touring = true }, modifier = Modifier.weight(1f).height(48.dp)) { Text(stringResource(R.string.first_run_finish)) }
			}
		}
	}
}

@Composable
private fun Choice(title: String, description: String, checked: Boolean, onChange: (Boolean) -> Unit) {
	Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
		Column(Modifier.weight(1f).padding(end = 16.dp)) {
			Text(title, style = MaterialTheme.typography.titleSmall)
			Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
		}
		Switch(checked = checked, onCheckedChange = onChange)
	}
}

private data class TourCard(val icon: Int, val title: Int, val text: Int)

private val tour = listOf(
	TourCard(R.drawable.ic_schedule, R.string.first_run_tour_fits_title, R.string.first_run_tour_fits_text),
	TourCard(R.drawable.ic_download, R.string.first_run_tour_downloads_title, R.string.first_run_tour_downloads_text),
	TourCard(R.drawable.ic_settings, R.string.first_run_tour_settings_title, R.string.first_run_tour_settings_text),
)

/** Three short cards over a dimmed Home, closed with Close or Back at any point. */
@Composable
private fun Tour(onClose: () -> Unit) {
	var index by remember { mutableIntStateOf(0) }
	val card = tour[index]
	Box(Modifier.fillMaxSize().coversBelow().background(Color.Black.copy(alpha = 0.6f)).safeDrawingPadding().padding(16.dp), contentAlignment = Alignment.BottomCenter) {
		Column(Modifier.widthIn(max = 480.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(LumaFinColors.Surface).padding(20.dp)) {
			Text(
				stringResource(R.string.first_run_tour_progress, index + 1, tour.size),
				style = MaterialTheme.typography.labelLarge,
				color = LumaFinColors.Accent,
			)
			Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
				Icon(painterResource(card.icon), contentDescription = null, tint = LumaFinColors.Accent, modifier = Modifier.size(24.dp))
				Text(stringResource(card.title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 10.dp))
			}
			Text(stringResource(card.text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
			Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
				val last = index == tour.lastIndex
				Button(onClick = { if (last) onClose() else index++ }) {
					Text(stringResource(if (last) R.string.first_run_tour_done else R.string.first_run_tour_next))
				}
				if (!last) TextButton(onClick = onClose) { Text(stringResource(R.string.first_run_close)) }
			}
		}
	}
}
