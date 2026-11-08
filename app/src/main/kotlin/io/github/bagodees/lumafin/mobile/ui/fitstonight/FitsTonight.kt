package io.github.bagodees.lumafin.mobile.ui.fitstonight

import java.time.LocalTime
import java.util.UUID

/** "Fits tonight" (#87): titles that fit the time you have, with the reason each was chosen. */

/** The time choices, in minutes; [UNTIL] counts down to a chosen clock time instead. */
enum class FitsTime(val minutes: Int) {
	HALF_HOUR(30),
	HOUR(60),
	HOUR_AND_HALF(90),
	TWO_HOURS(120),
	THREE_HOURS(180),
	UNTIL(-1);

	companion object {
		val Default = HOUR
		fun fromMinutes(minutes: Int) = entries.firstOrNull { it.minutes == minutes } ?: Default
	}
}

/** Minutes from [now] until [until]; a time that has already passed today means tomorrow. */
fun minutesUntil(now: LocalTime, until: LocalTime): Int {
	val difference = (until.toSecondOfDay() - now.toSecondOfDay()) / 60
	return if (difference > 0) difference else difference + 24 * 60
}

enum class FitsGroup { RESUME, NEXT_EPISODE, SOMETHING_NEW, UNKNOWN_LENGTH }

/**
 * A title that might fit. [runtimeTicks] is its full length (null or 0 when unknown), [positionTicks]
 * how far it has been watched, and [followingRuntimeTicks] the lengths of the episodes after a next
 * episode ([followingIds], in order), so two or more can be offered back to back.
 */
data class FitsCandidate(
	val id: UUID,
	val group: FitsGroup,
	val runtimeTicks: Long?,
	val positionTicks: Long = 0,
	val followingRuntimeTicks: List<Long> = emptyList(),
	val followingIds: List<UUID> = emptyList(),
)

/** A title that fits: [episodes] to play back to back (1 for movies) and the [minutes] they take. */
data class FitsPick(val candidate: FitsCandidate, val minutes: Int, val episodes: Int = 1) {
	/** What to play, in order: the title, then the following episodes that fit. */
	val playQueue: List<UUID> get() = listOf(candidate.id) + candidate.followingIds.take(episodes - 1)
}

private const val TICKS_PER_MINUTE = 600_000_000L
/** Less than this left counts as finished. */
private const val ALMOST_FINISHED_MINUTES = 2
const val MAX_PER_GROUP = 4
const val MAX_PICKS = 12
private const val MAX_UNKNOWN = 4
private const val MAX_EPISODES = 3

private fun Long.toMinutesRoundedUp() = ((this + TICKS_PER_MINUTE - 1) / TICKS_PER_MINUTE).toInt()

/**
 * Picks what fits in [available] minutes. Resumes count only the time left; next episodes may run
 * back to back; unknown lengths are never assumed to fit and only fill leftover room. Within a group
 * the title that uses the time best (closest to the limit) comes first.
 */
fun pickFits(candidates: List<FitsCandidate>, available: Int): Map<FitsGroup, List<FitsPick>> {
	val picks = mutableMapOf<FitsGroup, MutableList<FitsPick>>()
	val unknown = mutableListOf<FitsPick>()
	for (candidate in candidates.distinctBy { it.id }) {
		val runtime = candidate.runtimeTicks?.takeIf { it > 0 }
		if (runtime == null) {
			if (candidate.group != FitsGroup.RESUME) unknown += FitsPick(candidate.copy(group = FitsGroup.UNKNOWN_LENGTH), minutes = 0)
			continue
		}
		val left = (runtime - candidate.positionTicks.coerceIn(0, runtime)).toMinutesRoundedUp()
		if (candidate.positionTicks > 0 && left < ALMOST_FINISHED_MINUTES) continue
		if (left > available) continue
		var minutes = left
		var episodes = 1
		// Back to back only from the start of an episode, and only through episodes we know the ids of
		val following = candidate.followingRuntimeTicks.take(minOf(MAX_EPISODES - 1, candidate.followingIds.size))
		if (candidate.group == FitsGroup.NEXT_EPISODE && candidate.positionTicks == 0L) for (next in following) {
			val more = next.takeIf { it > 0 }?.toMinutesRoundedUp() ?: break
			if (minutes + more > available) break
			minutes += more
			episodes++
		}
		picks.getOrPut(candidate.group) { mutableListOf() } += FitsPick(candidate, minutes, episodes)
	}

	val result = linkedMapOf<FitsGroup, List<FitsPick>>()
	var total = 0
	for (group in listOf(FitsGroup.RESUME, FitsGroup.NEXT_EPISODE, FitsGroup.SOMETHING_NEW)) {
		val chosen = picks[group].orEmpty().sortedByDescending { it.minutes }.take(MAX_PER_GROUP).take(MAX_PICKS - total)
		if (chosen.isNotEmpty()) result[group] = chosen
		total += chosen.size
	}
	val room = minOf(MAX_UNKNOWN, MAX_PICKS - total)
	if (room > 0 && unknown.isNotEmpty()) result[FitsGroup.UNKNOWN_LENGTH] = unknown.take(room)
	return result
}
