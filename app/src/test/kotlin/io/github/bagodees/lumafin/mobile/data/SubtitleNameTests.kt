package io.github.bagodees.lumafin.mobile.data

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import java.util.Locale

class SubtitleNameTests : FunSpec({
	beforeSpec { Locale.setDefault(Locale.US) }

	test("a language with its own title reads like English (UK)") {
		subtitleName(SubtitleInfo("eng", "UK", "UK - English - SUBRIP")) shouldBe "English (UK)"
		subtitleName(SubtitleInfo("spa", "Latin American", null)) shouldBe "Spanish (Latin American)"
	}

	test("a language alone, a title alone, or the display title") {
		subtitleName(SubtitleInfo("fra", null, "French - SUBRIP")) shouldBe "French"
		subtitleName(SubtitleInfo("ger", null, null)) shouldBe "German"
		subtitleName(SubtitleInfo("zho", "Mandarin Traditional", null)) shouldBe "Chinese (Mandarin Traditional)"
		subtitleName(SubtitleInfo(null, "Commentary", null)) shouldBe "Commentary"
		subtitleName(SubtitleInfo("und", null, "Unknown - SRT")) shouldBe "Unknown - SRT"
		subtitleName(SubtitleInfo(null, null, null)) shouldBe "Subtitles"
	}

	test("tracks sharing a language show their own names, the rest keep their language") {
		subtitleTracks(listOf(
			SubtitleInfo("eng", null, "English - SUBRIP"),
			SubtitleInfo("eng", "UK", "UK - English - SUBRIP"),
			SubtitleInfo("bul", null, "Bulgarian - SUBRIP"),
		)) shouldBe listOf(
			SubtitleTrack(null, "English"),
			SubtitleTrack(null, "English (UK)"),
			SubtitleTrack("bul", "Bulgarian"),
		)
	}

	test("a name still shared gets a number") {
		subtitleTracks(listOf(SubtitleInfo("eng", null, null), SubtitleInfo("eng", null, null))) shouldBe
			listOf(SubtitleTrack(null, "English 1"), SubtitleTrack(null, "English 2"))
	}
})
