package io.github.bagodees.lumafin.mobile.ui.details

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.sdk.model.api.BaseItemKind

class ThemeMusicTests : FunSpec({
	test("theme music is off unless turned on") {
		playsThemeMusic(enabled = false, BaseItemKind.MOVIE, otherAudioPlaying = false, casting = false) shouldBe false
		playsThemeMusic(enabled = true, BaseItemKind.MOVIE, otherAudioPlaying = false, casting = false) shouldBe true
	}

	test("only movie and show pages play it") {
		playsThemeMusic(enabled = true, BaseItemKind.SERIES, otherAudioPlaying = false, casting = false) shouldBe true
		playsThemeMusic(enabled = true, BaseItemKind.EPISODE, otherAudioPlaying = false, casting = false) shouldBe false
		playsThemeMusic(enabled = true, BaseItemKind.PERSON, otherAudioPlaying = false, casting = false) shouldBe false
		playsThemeMusic(enabled = true, null, otherAudioPlaying = false, casting = false) shouldBe false
	}

	test("never over other audio or while casting") {
		playsThemeMusic(enabled = true, BaseItemKind.MOVIE, otherAudioPlaying = true, casting = false) shouldBe false
		playsThemeMusic(enabled = true, BaseItemKind.MOVIE, otherAudioPlaying = false, casting = true) shouldBe false
	}
})
