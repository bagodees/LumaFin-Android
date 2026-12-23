package io.github.bagodees.lumafin.mobile.ui.home

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.sdk.api.client.exception.InvalidStatusException
import org.jellyfin.sdk.api.client.exception.TimeoutException

class HomeSignInTests : FunSpec({
	test("Home asks to sign in again only when the server turned the sign-in away") {
		signInEnded(IllegalStateException("No Home rows loaded", InvalidStatusException(401))) shouldBe true
		signInEnded(IllegalStateException("No Home rows loaded", InvalidStatusException(502))) shouldBe false
		signInEnded(IllegalStateException("No Home rows loaded", TimeoutException("Slow"))) shouldBe false
		signInEnded(IllegalStateException("No Home rows loaded")) shouldBe false
	}
})
