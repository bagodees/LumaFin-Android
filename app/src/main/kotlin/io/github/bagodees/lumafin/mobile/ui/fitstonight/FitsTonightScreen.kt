package io.github.bagodees.lumafin.mobile.ui.fitstonight

import androidx.compose.foundation.lazy.rememberLazyListState
import android.app.Application
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import io.github.bagodees.lumafin.mobile.LumaFinApplication
import io.github.bagodees.lumafin.mobile.R
import io.github.bagodees.lumafin.mobile.data.landscapeImage
import io.github.bagodees.lumafin.mobile.ui.common.LocalNavigator
import io.github.bagodees.lumafin.mobile.ui.common.Route
import io.github.bagodees.lumafin.mobile.ui.common.currentMetrics
import io.github.bagodees.lumafin.mobile.ui.common.titleFor
import io.github.bagodees.lumafin.mobile.ui.player.PlayerActivity
import io.github.bagodees.lumafin.mobile.ui.theme.LumaFinColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import timber.log.Timber
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** What Fits tonight can choose from; loaded once per visit, then picked again whenever the time changes. */
class FitsTonightViewModel(application: Application) : AndroidViewModel(application) {
	private val app = application as LumaFinApplication
	private val _loaded = MutableStateFlow<FitsCandidates?>(null)
	val loaded = _loaded.asStateFlow()

	init {
		viewModelScope.launch {
			val api = app.sessions.api ?: return@launch
			_loaded.value = try {
				FitsTonightRepository(api).load()
			} catch (error: CancellationException) {
				throw error
			} catch (error: Exception) {
				Timber.w(error, "Fits tonight didn't load")
				FitsCandidates(emptyList(), emptyMap())
			}
		}
	}
}

@Composable
fun FitsTonightScreen(application: LumaFinApplication, viewModel: FitsTonightViewModel = viewModel()) {
	val session by application.sessions.session.collectAsState()
	val userId = session?.userId ?: return
	val api = application.sessions.api ?: return
	val settings = application.settings
	val loaded by viewModel.loaded.collectAsState()
	val metrics = currentMetrics()

	var choice by remember { mutableStateOf(FitsTime.fromMinutes(settings.fitsMinutes(userId))) }
	var until by remember { mutableStateOf(settings.fitsUntil(userId)) }
	var pickingUntil by remember { mutableStateOf(false) }
	// The clock moves on while the page is open; end times and "Until" follow it each minute
	var now by remember { mutableStateOf(LocalTime.now()) }
	LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(60_000); now = LocalTime.now() } }
	val available = if (choice == FitsTime.UNTIL) minutesUntil(now, LocalTime.ofSecondOfDay(until * 60L)) else choice.minutes
	val picks = remember(loaded, available) { loaded?.let { pickFits(it.candidates, available) } }

	fun choose(time: FitsTime) {
		choice = time
		settings.setFitsMinutes(userId, time.minutes)
	}

	LazyVerticalGrid(
		columns = GridCells.Adaptive(minSize = 340.dp),
		modifier = Modifier.fillMaxSize().safeDrawingPadding(),
		contentPadding = PaddingValues(start = metrics.gutter, end = metrics.gutter, top = 16.dp, bottom = 24.dp),
		horizontalArrangement = Arrangement.spacedBy(16.dp),
		verticalArrangement = Arrangement.spacedBy(12.dp),
	) {
		item(span = { GridItemSpan(maxLineSpan) }) {
			Column {
				Text(stringResource(R.string.fits_tonight), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
				Text(
					stringResource(R.string.fits_tonight_question),
					style = MaterialTheme.typography.bodyLarge,
					color = MaterialTheme.colorScheme.onSurfaceVariant,
					modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
				)
				LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
					items(FitsTime.entries) { time ->
						val label = if (time == FitsTime.UNTIL) stringResource(R.string.fits_time_until, formatClock(LocalTime.ofSecondOfDay(until * 60L)))
						else stringResource(timeLabel(time))
						FilterChip(
							selected = time == choice,
							onClick = { if (time == FitsTime.UNTIL) pickingUntil = true else choose(time) },
							label = { Text(label) },
						)
					}
				}
			}
		}
		when {
			picks == null -> item(span = { GridItemSpan(maxLineSpan) }) {
				Column(Modifier.fillMaxWidth().padding(top = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
					CircularProgressIndicator()
					Text(stringResource(R.string.fits_loading), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp))
				}
			}
			picks.isEmpty() -> item(span = { GridItemSpan(maxLineSpan) }) {
				Text(stringResource(R.string.fits_nothing), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 32.dp))
			}
			else -> picks.forEach { (group, groupPicks) ->
				item(span = { GridItemSpan(maxLineSpan) }) {
					Text(
						stringResource(groupLabel(group)),
						style = MaterialTheme.typography.titleMedium,
						fontWeight = FontWeight.SemiBold,
						modifier = Modifier.padding(top = 12.dp),
					)
				}
				items(groupPicks, key = { it.candidate.id }) { pick ->
					val item = loaded?.items?.get(pick.candidate.id) ?: return@items
					FitsCard(application, pick, item, loaded!!.items, now)
				}
			}
		}
	}

	if (pickingUntil) UntilDialog(now, selected = until, onDismiss = { pickingUntil = false }) { minutes ->
		pickingUntil = false
		until = minutes
		settings.setFitsUntil(userId, minutes)
		choose(FitsTime.UNTIL)
	}
}

/** A wide card with the reason it was picked and when it would end. Tap plays; a long press opens the title. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FitsCard(application: LumaFinApplication, pick: FitsPick, item: BaseItemDto, items: Map<java.util.UUID, BaseItemDto>, now: LocalTime) {
	val context = LocalContext.current
	val navigator = LocalNavigator.current
	val api = application.sessions.api ?: return
	val length = formatLength(pick.minutes)
	val reason = when (pick.candidate.group) {
		FitsGroup.RESUME -> stringResource(R.string.fits_reason_resume, length)
		FitsGroup.NEXT_EPISODE -> if (pick.episodes > 1) stringResource(R.string.fits_reason_episodes, pick.episodes, length)
			else stringResource(R.string.fits_reason_next_episode, length)
		FitsGroup.SOMETHING_NEW -> {
			val base = stringResource(if (item.userData?.isFavorite == true) R.string.fits_reason_favorite else R.string.fits_reason_unwatched, length)
			item.communityRating?.let { "$base · ★ ${"%.1f".format(it)}" } ?: base
		}
		FitsGroup.UNKNOWN_LENGTH -> stringResource(R.string.fits_reason_unknown)
	}
	val episodeLine = if (item.type == BaseItemKind.EPISODE) listOfNotNull(
		item.parentIndexNumber?.let { season -> item.indexNumber?.let { "S$season:E$it" } },
		item.name,
	).joinToString(" · ") else null

	Row(
		Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(LumaFinColors.Surface)
			.combinedClickable(
				onClick = {
					val queue = pick.playQueue.filter { it in items }
					// Casting plays the first title on the other screen; back to back is for this device
					if (!application.cast.playOnCurrent(api, item)) context.startActivity(
						if (queue.size > 1) PlayerActivity.queueIntent(context, queue) else PlayerActivity.intent(context, item.id),
					)
				},
				onLongClick = { navigator.open(Route.Item(item.id)) },
			)
			.padding(10.dp),
		verticalAlignment = Alignment.CenterVertically,
	) {
		Box(Modifier.width(132.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(8.dp)).background(LumaFinColors.Raised)) {
			AsyncImage(model = api.landscapeImage(item, maxWidth = 400), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
		}
		Column(Modifier.padding(start = 12.dp).weight(1f)) {
			Text(titleFor(item), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
			if (episodeLine != null) Text(episodeLine, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
			Text(reason, style = MaterialTheme.typography.bodySmall, color = LumaFinColors.Accent, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
			if (pick.candidate.group != FitsGroup.UNKNOWN_LENGTH) Text(
				stringResource(R.string.fits_ends_at, formatClock(now.plusMinutes(pick.minutes.toLong()))),
				style = MaterialTheme.typography.bodySmall,
				color = MaterialTheme.colorScheme.onSurfaceVariant,
			)
		}
	}
}

/** "Until": a time to finish by, in 15-minute steps over the next 12 hours. */
@Composable
private fun UntilDialog(now: LocalTime, selected: Int, onDismiss: () -> Unit, onPicked: (Int) -> Unit) {
	val first = ((now.toSecondOfDay() / 60) / 15 + 1) * 15
	val times = (0 until 48).map { (first + it * 15) % (24 * 60) }
	// Opens on the time picked last, a little above it so the times before it show too
	val list = rememberLazyListState(initialFirstVisibleItemIndex = (times.indexOf(selected) - 2).coerceAtLeast(0))
	AlertDialog(
		onDismissRequest = onDismiss,
		title = { Text(stringResource(R.string.fits_until_title)) },
		text = {
			LazyColumn(state = list) {
				items(times) { minutes ->
					Text(
						formatClock(LocalTime.ofSecondOfDay(minutes * 60L)),
						style = MaterialTheme.typography.bodyLarge,
						color = if (minutes == selected) LumaFinColors.Accent else Color.Unspecified,
						fontWeight = if (minutes == selected) FontWeight.SemiBold else null,
						modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { onPicked(minutes) }.padding(horizontal = 8.dp, vertical = 12.dp),
					)
				}
			}
		},
		confirmButton = {},
		dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
	)
}

private fun timeLabel(time: FitsTime) = when (time) {
	FitsTime.HALF_HOUR -> R.string.fits_time_30
	FitsTime.HOUR -> R.string.fits_time_60
	FitsTime.HOUR_AND_HALF -> R.string.fits_time_90
	FitsTime.TWO_HOURS -> R.string.fits_time_120
	FitsTime.THREE_HOURS, FitsTime.UNTIL -> R.string.fits_time_180
}

private fun groupLabel(group: FitsGroup) = when (group) {
	FitsGroup.RESUME -> R.string.fits_group_resume
	FitsGroup.NEXT_EPISODE -> R.string.fits_group_next_episode
	FitsGroup.SOMETHING_NEW -> R.string.fits_group_something_new
	FitsGroup.UNKNOWN_LENGTH -> R.string.fits_group_unknown
}

private fun formatClock(time: LocalTime): String = time.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))

/** "38 min", "2 h" or "1 h 32 m", like the TV app. */
internal fun formatLength(minutes: Int): String = when {
	minutes < 60 -> "$minutes min"
	minutes % 60 == 0 -> "${minutes / 60} h"
	else -> "${minutes / 60} h ${minutes % 60} m"
}
