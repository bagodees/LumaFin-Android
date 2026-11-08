package io.github.bagodees.lumafin.mobile.ui.fitstonight

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.itemsApi
import org.jellyfin.sdk.api.client.extensions.tvShowsApi
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ItemFilter
import org.jellyfin.sdk.model.api.ItemSortBy
import org.jellyfin.sdk.model.api.SortOrder
import org.jellyfin.sdk.model.api.request.GetItemsRequest
import org.jellyfin.sdk.model.api.request.GetNextUpRequest
import org.jellyfin.sdk.model.api.request.GetResumeItemsRequest
import timber.log.Timber
import java.util.UUID

/** Everything "Fits tonight" can choose from, with the items kept for their artwork and names. */
data class FitsCandidates(val candidates: List<FitsCandidate>, val items: Map<UUID, BaseItemDto>)

private const val RESUME_LIMIT = 20
private const val NEXT_UP_LIMIT = 20
private const val FAVORITE_LIMIT = 50
private const val NEW_LIMIT = 150
private const val FOLLOWING_EPISODES = 2

/**
 * Reads what might fit, without scanning the whole library: Continue Watching, Next Up (with the
 * following episodes' lengths) and unwatched movies, favorites first, then well rated and recent.
 * Only reads; nothing is played or marked.
 */
class FitsTonightRepository(private val api: ApiClient) {
	suspend fun load(): FitsCandidates = withContext(Dispatchers.IO) {
		coroutineScope {
			val resume = async {
				read("resume") {
					api.itemsApi.getResumeItems(GetResumeItemsRequest(
						limit = RESUME_LIMIT,
						includeItemTypes = setOf(BaseItemKind.MOVIE, BaseItemKind.EPISODE),
						imageTypeLimit = 1,
						enableTotalRecordCount = false,
					)).content.items
				}
			}
			val nextUp = async {
				read("next up") {
					api.tvShowsApi.getNextUp(GetNextUpRequest(
						limit = NEXT_UP_LIMIT,
						imageTypeLimit = 1,
						enableResumable = false,
					)).content.items
				}
			}
			val favorites = async { read("favorite movies") { unwatchedMovies(favorites = true, limit = FAVORITE_LIMIT) } }
			val rated = async { read("rated movies") { unwatchedMovies(favorites = false, limit = NEW_LIMIT) } }

			val nextEpisodes = nextUp.await()
			// The following episodes' lengths, so a short show can offer two back to back
			val following = nextEpisodes.map { episode ->
				async { episode.id to read("following episodes") { followingEpisodes(episode) } }
			}.awaitAll().toMap()

			val items = linkedMapOf<UUID, BaseItemDto>()
			val candidates = mutableListOf<FitsCandidate>()
			fun add(item: BaseItemDto, group: FitsGroup, followingEpisodes: List<BaseItemDto> = emptyList()) {
				if (candidates.any { it.id == item.id }) return
				items[item.id] = item
				// Stop at the first episode without a known length, so back to back never guesses
				val known = followingEpisodes.takeWhile { (it.runTimeTicks ?: 0) > 0 }
				known.forEach { items[it.id] = it }
				candidates += FitsCandidate(item.id, group, item.runTimeTicks, item.userData?.playbackPositionTicks ?: 0,
					known.map { it.runTimeTicks!! }, known.map { it.id })
			}
			resume.await().forEach { add(it, FitsGroup.RESUME) }
			nextEpisodes.forEach { episode -> add(episode, FitsGroup.NEXT_EPISODE, following[episode.id].orEmpty()) }
			(favorites.await() + rated.await()).forEach { add(it, FitsGroup.SOMETHING_NEW) }
			FitsCandidates(candidates, items)
		}
	}

	private suspend fun unwatchedMovies(favorites: Boolean, limit: Int) = api.itemsApi.getItems(GetItemsRequest(
		includeItemTypes = setOf(BaseItemKind.MOVIE),
		recursive = true,
		filters = setOfNotNull(ItemFilter.IS_UNPLAYED, if (favorites) ItemFilter.IS_FAVORITE else null),
		sortBy = setOf(ItemSortBy.COMMUNITY_RATING, ItemSortBy.DATE_CREATED),
		sortOrder = setOf(SortOrder.DESCENDING),
		imageTypeLimit = 1,
		limit = limit,
		enableTotalRecordCount = false,
	)).content.items

	private suspend fun followingEpisodes(episode: BaseItemDto): List<BaseItemDto> {
		val seriesId = episode.seriesId ?: return emptyList()
		return api.tvShowsApi.getEpisodes(
			seriesId = seriesId,
			startItemId = episode.id,
			isMissing = false,
			limit = FOLLOWING_EPISODES + 1,
		).content.items.dropWhile { it.id == episode.id }.take(FOLLOWING_EPISODES)
	}

	private suspend fun <T> read(what: String, block: suspend () -> List<T>): List<T> = try {
		block()
	} catch (err: kotlinx.coroutines.CancellationException) {
		throw err
	} catch (err: Exception) {
		Timber.w(err, "Fits tonight: couldn't load %s", what)
		emptyList()
	}
}
