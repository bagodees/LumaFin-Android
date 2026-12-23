package io.github.bagodees.lumafin.mobile.ui.home

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.bagodees.lumafin.core.seerr.SeerrClient
import io.github.bagodees.lumafin.core.seerr.SeerrItem
import io.github.bagodees.lumafin.mobile.LumaFinApplication
import io.github.bagodees.lumafin.mobile.R
import io.github.bagodees.lumafin.mobile.ui.fitstonight.FitsTime
import io.github.bagodees.lumafin.mobile.ui.fitstonight.FitsTonightRepository
import io.github.bagodees.lumafin.mobile.ui.fitstonight.pickFits
import io.github.bagodees.lumafin.mobile.ui.signin.ConnectionFailure
import io.github.bagodees.lumafin.mobile.ui.signin.classifyConnectionFailure
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.itemsApi
import org.jellyfin.sdk.api.client.extensions.tvShowsApi
import org.jellyfin.sdk.api.client.extensions.userLibraryApi
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ItemFields
import org.jellyfin.sdk.model.api.request.GetLatestMediaRequest
import org.jellyfin.sdk.model.api.request.GetNextUpRequest
import org.jellyfin.sdk.model.api.request.GetResumeItemsRequest
import timber.log.Timber
import java.util.UUID

sealed interface HomeRow {
	val title: String

	data class Items(override val title: String, val items: List<BaseItemDto>, val landscape: Boolean) : HomeRow
	data class Seerr(override val title: String, val items: List<SeerrItem>) : HomeRow
}

private data class HomeRowSpec(val title: String, val landscape: Boolean)

/** [signInEnded]: the server no longer accepts this sign-in (its device was removed, say), so trying again can't help. */
data class HomeState(val loading: Boolean = true, val rows: List<HomeRow> = emptyList(), val failed: Boolean = false, val signInEnded: Boolean = false)

/** Whether Home failed because the server turned the sign-in away, rather than a connection that may come back. */
fun signInEnded(error: Throwable) = classifyConnectionFailure(error) == ConnectionFailure.SIGN_IN

class HomeViewModel(application: Application) : AndroidViewModel(application) {
	private val app = application as LumaFinApplication
	private val cache = HomeCache(HomeCache.dirFor(application.cacheDir))
	private val _state = MutableStateFlow(HomeState())
	val state: StateFlow<HomeState> = _state.asStateFlow()
	private var loading: Job? = null
	private var loadedAt = 0L
	/** The settings that decide which rows Home has, as of the last load */
	private var loadedRows = rowSettings()

	private fun rowSettings() = app.settings.seerrRows to app.settings.fitsRow

	/** Home is showing again (from another tab, say): reload if a row was turned on or off in Settings. */
	fun shown() {
		if (rowSettings() != loadedRows) refresh(quiet = true)
	}

	init {
		refresh()
	}

	/**
	 * Coming back to Home (from the player, a title page or another app): fresh rows, so Continue Watching
	 * and Next Up show what was just watched. No spinner, and not again within a few seconds.
	 */
	fun refreshQuietly() {
		if (loading?.isActive == true || SystemClock.elapsedRealtime() - loadedAt < 3_000) return
		refresh(quiet = true)
	}

	fun refresh(quiet: Boolean = false) {
		val api = app.sessions.api ?: return
		val session = app.sessions.session.value ?: return
		if (!quiet) _state.value = _state.value.copy(loading = true, failed = false, signInEnded = false)
		loading?.cancel()
		loadedRows = rowSettings()
		loading = viewModelScope.launch {
			try {
				withContext(Dispatchers.IO) { load(api, session.serverUrl, session.userId, quiet) }
				loadedAt = SystemClock.elapsedRealtime()
			} catch (error: CancellationException) {
				throw error
			} catch (error: Exception) {
				Timber.w(error, "Home didn't load")
				// A quiet refresh that fails keeps the rows already shown
				_state.value = _state.value.copy(loading = false, failed = !quiet || _state.value.rows.isEmpty(), signInEnded = signInEnded(error))
			}
		}
	}

	/**
	 * Shows the rows saved last time straight away, then puts each fresh row in its place as it arrives,
	 * library rows first. Seerr rows start once the library rows are in, so they never hold those up.
	 */
	private suspend fun load(api: ApiClient, serverUrl: String, userId: UUID, quiet: Boolean) = coroutineScope {
		val context = getApplication<Application>()
		val saved = if (_state.value.rows.isEmpty()) cache.read(serverUrl, userId) else emptyList()
		val shown = _state.value.rows.ifEmpty { saved }
		if (saved.isNotEmpty()) _state.value = HomeState(loading = !quiet, rows = saved)

		val fields = setOf(ItemFields.OVERVIEW, ItemFields.PRIMARY_IMAGE_ASPECT_RATIO)
		val libraryRows: List<Pair<HomeRowSpec, suspend () -> List<BaseItemDto>>> = listOfNotNull(
			HomeRowSpec(context.getString(R.string.home_continue_watching), landscape = true) to suspend {
				api.itemsApi.getResumeItems(GetResumeItemsRequest(limit = 20, fields = fields, enableTotalRecordCount = false)).content.items
			},
			HomeRowSpec(context.getString(R.string.home_next_up), landscape = true) to suspend {
				api.tvShowsApi.getNextUp(GetNextUpRequest(limit = 20, fields = fields, enableResumable = false)).content.items
			},
			// Fits in an hour (#87), when turned on: the Fits tonight picks for one hour, in the same order
			if (!app.settings.fitsRow) null else HomeRowSpec(context.getString(R.string.home_section_fits_tonight), landscape = true) to suspend {
				val loaded = FitsTonightRepository(api).load()
				pickFits(loaded.candidates, FitsTime.HOUR.minutes).values.flatten().mapNotNull { loaded.items[it.candidate.id] }
			},
			HomeRowSpec(context.getString(R.string.home_recent_movies), landscape = false) to suspend {
				api.userLibraryApi.getLatestMedia(GetLatestMediaRequest(includeItemTypes = setOf(BaseItemKind.MOVIE), limit = 20, fields = fields)).content
			},
			HomeRowSpec(context.getString(R.string.home_recent_shows), landscape = false) to suspend {
				// Grouped, so a show with new episodes appears once
				api.userLibraryApi.getLatestMedia(GetLatestMediaRequest(includeItemTypes = setOf(BaseItemKind.EPISODE), limit = 20, fields = fields, groupItems = true)).content
			},
		)
		val seerrOn = app.settings.seerrRows
		val seerrTitles = if (!seerrOn) emptyList() else
			listOf(context.getString(R.string.seerr_my_requests)) + SeerrClient.discoverRows.map { (key, _) -> context.getString(seerrRowTitle(key)) }

		// Every row's place, in order; null until it has loaded
		val slots = arrayOfNulls<HomeRow>(libraryRows.size + seerrTitles.size)
		val loaded = BooleanArray(slots.size)
		val lock = Any()
		fun publish(done: Boolean) = synchronized(lock) {
			val titles = libraryRows.map { it.first.title } + seerrTitles
			val rows = titles.indices.mapNotNull { i -> if (loaded[i]) slots[i] else shown.firstOrNull { it.title == titles[i] } }
				.filter { row -> when (row) { is HomeRow.Items -> row.items.isNotEmpty(); is HomeRow.Seerr -> row.items.isNotEmpty() } }
			_state.value = HomeState(loading = !done && !quiet, rows = rows)
		}
		fun place(i: Int, row: HomeRow?) {
			synchronized(lock) { slots[i] = row; loaded[i] = true }
			publish(done = false)
		}

		var failures = 0
		var firstError: Exception? = null
		libraryRows.mapIndexed { i, (spec, fetch) ->
			async {
				val items = try { fetch() } catch (error: CancellationException) { throw error } catch (error: Exception) {
					Timber.w(error, "Home row didn't load: ${spec.title}")
					synchronized(lock) { failures++; firstError = firstError ?: error }
					null
				}
				// A row that failed keeps what was shown before, if anything
				if (items != null) place(i, HomeRow.Items(spec.title, items, spec.landscape))
			}
		}.awaitAll()
		if (failures == libraryRows.size) throw IllegalStateException("No Home rows loaded", firstError)
		if (failures == 0) cache.write(serverUrl, userId, slots.take(libraryRows.size).filterIsInstance<HomeRow.Items>().filter { it.items.isNotEmpty() })

		// Seerr rows come last, like on the TV, and only when the server has SeerrFin and they're turned on
		if (seerrOn) {
			val first = libraryRows.size
			val requests = async { place(first, HomeRow.Seerr(seerrTitles[0], SeerrClient.myRequests(api).orEmpty())) }
			val discover = SeerrClient.discoverRows.mapIndexed { i, (_, path) ->
				async { place(first + 1 + i, HomeRow.Seerr(seerrTitles[1 + i], SeerrClient.discover(api, path).orEmpty())) }
			}
			(discover + requests).awaitAll()
		}
		publish(done = true)
	}

	private fun seerrRowTitle(key: String) = when (key) {
		"trending_movies" -> R.string.seerr_trending_movies
		"trending_shows" -> R.string.seerr_trending_shows
		"upcoming_movies" -> R.string.seerr_upcoming_movies
		else -> R.string.seerr_upcoming_shows
	}
}
