package io.github.bagodees.lumafin.mobile.ui.theme

import androidx.compose.ui.graphics.Color
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class AccentColorTests : FunSpec({
	afterEach { LumaFinColors.accent = AccentColor.LUMAFIN }

	test("LumaFin cyan comes first and keeps the original navy") {
		AccentColor.entries.first() shouldBe AccentColor.LUMAFIN
		LumaFinColors.Background shouldBe Color(0xFF080D1C)
		LumaFinColors.Raised shouldBe Color(0xFF1B2A45)
	}

	test("Another accent tints the backgrounds with its hue at the same darkness, like the TV app") {
		LumaFinColors.accent = AccentColor.VIOLET
		LumaFinColors.Background shouldBe Color(0xFF0D081C)
		LumaFinColors.Raised shouldBe Color(0xFF251B45)
		LumaFinColors.Blue shouldBe LumaFinColors.Accent
	}

	test("Selected text stays apart from the accent") {
		LumaFinColors.SelectedText shouldBe LumaFinColors.Purple
		LumaFinColors.accent = AccentColor.VIOLET
		LumaFinColors.SelectedText shouldBe LumaFinColors.Cyan
	}
})
