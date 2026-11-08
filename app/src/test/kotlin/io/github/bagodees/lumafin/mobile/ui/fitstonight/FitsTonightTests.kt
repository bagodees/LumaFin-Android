package io.github.bagodees.lumafin.mobile.ui.fitstonight

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import java.time.LocalTime
import java.util.UUID

private const val MINUTE = 600_000_000L

class FitsTonightTests : FunSpec({
	fun candidate(group: FitsGroup, minutes: Long?, watched: Long = 0, following: List<Long> = emptyList()) =
		FitsCandidate(UUID.randomUUID(), group, minutes?.times(MINUTE), watched * MINUTE, following.map { it * MINUTE },
			following.map { UUID.randomUUID() })

	test("a resume counts only the time left") {
		val movie = candidate(FitsGroup.RESUME, 133, watched = 95)
		pickFits(listOf(movie), 60)[FitsGroup.RESUME]!!.single().minutes shouldBe 38
		pickFits(listOf(movie), 30)[FitsGroup.RESUME] shouldBe null
	}

	test("almost finished titles are left out") {
		pickFits(listOf(candidate(FitsGroup.RESUME, 100, watched = 99)), 60).isEmpty() shouldBe true
	}

	test("unknown lengths are never assumed to fit and go last") {
		val unknown = candidate(FitsGroup.SOMETHING_NEW, null)
		val known = candidate(FitsGroup.SOMETHING_NEW, 90)
		val result = pickFits(listOf(unknown, known), 120)
		result.keys.toList() shouldContainExactly listOf(FitsGroup.SOMETHING_NEW, FitsGroup.UNKNOWN_LENGTH)
		result[FitsGroup.SOMETHING_NEW]!!.single().candidate.id shouldBe known.id
		result[FitsGroup.UNKNOWN_LENGTH]!!.single().candidate.id shouldBe unknown.id
	}

	test("next episodes run back to back while they fit") {
		val sitcom = candidate(FitsGroup.NEXT_EPISODE, 22, following = listOf(22, 22, 22))
		val pick = pickFits(listOf(sitcom), 60)[FitsGroup.NEXT_EPISODE]!!.single()
		pick.episodes shouldBe 2
		pick.minutes shouldBe 44
		// Plays exactly the episodes that fit, in order
		pick.playQueue shouldContainExactly listOf(sitcom.id, sitcom.followingIds[0])
	}

	test("a single title plays on its own") {
		val movie = candidate(FitsGroup.SOMETHING_NEW, 90)
		pickFits(listOf(movie), 120)[FitsGroup.SOMETHING_NEW]!!.single().playQueue shouldContainExactly listOf(movie.id)
		val longEpisode = candidate(FitsGroup.NEXT_EPISODE, 50, following = listOf(50))
		pickFits(listOf(longEpisode), 60)[FitsGroup.NEXT_EPISODE]!!.single().playQueue shouldContainExactly listOf(longEpisode.id)
	}

	test("groups come in order, and the title that uses the time best comes first") {
		val short = candidate(FitsGroup.NEXT_EPISODE, 21)
		val long = candidate(FitsGroup.NEXT_EPISODE, 52)
		val movie = candidate(FitsGroup.SOMETHING_NEW, 58)
		val resume = candidate(FitsGroup.RESUME, 120, watched = 100)
		val result = pickFits(listOf(movie, short, long, resume), 60)
		result.keys.toList() shouldContainExactly listOf(FitsGroup.RESUME, FitsGroup.NEXT_EPISODE, FitsGroup.SOMETHING_NEW)
		result[FitsGroup.NEXT_EPISODE]!!.map { it.candidate.id } shouldContainExactly listOf(long.id, short.id)
	}

	test("the list stays short") {
		val many = List(30) { candidate(FitsGroup.values()[it % 3], 20) }
		pickFits(many, 60).values.sumOf { it.size } shouldBe MAX_PICKS
	}

	test("Until counts down to the chosen time, past midnight too") {
		minutesUntil(LocalTime.of(21, 0), LocalTime.of(23, 0)) shouldBe 120
		minutesUntil(LocalTime.of(23, 30), LocalTime.of(0, 30)) shouldBe 60
		FitsTime.fromMinutes(90) shouldBe FitsTime.HOUR_AND_HALF
		FitsTime.fromMinutes(7) shouldBe FitsTime.Default
	}
})
