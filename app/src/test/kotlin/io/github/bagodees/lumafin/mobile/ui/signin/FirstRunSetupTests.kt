package io.github.bagodees.lumafin.mobile.ui.signin

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import org.jellyfin.sdk.api.client.exception.InvalidStatusException
import org.jellyfin.sdk.api.client.exception.SecureConnectionException
import org.jellyfin.sdk.api.client.exception.TimeoutException
import org.jellyfin.sdk.discovery.RecommendedServerIssue
import org.jellyfin.sdk.Jellyfin
import org.jellyfin.sdk.model.ServerVersion

class FirstRunSetupTests : FunSpec({
	test("Who's watching is skipped when a server shows one user or none") {
		skipsWhoIsWatching(0) shouldBe true
		skipsWhoIsWatching(1) shouldBe true
		skipsWhoIsWatching(2) shouldBe false
	}

	test("Make it yours shows its step label only on the guided path") {
		val setup = FirstRunSetup(firstRun = true)
		setup.showPersonalize()
		setup.personalize.value?.guided shouldBe true
		setup.closePersonalize()
		setup.guided shouldBe false
		setup.personalize.value shouldBe null
		// Opened again later, it has no step label
		setup.showPersonalize(fromSettings = true)
		setup.personalize.value?.guided shouldBe false
		FirstRunSetup(firstRun = true).apply { showPersonalize(fromSettings = true) }.personalize.value?.guided shouldBe false
		FirstRunSetup(firstRun = false).guided shouldBe false
	}

	// The cases below are the TV app's, so both apps explain a failed connection the same way
	test("a server that can't be reached is explained as unreachable") {
		serverAdditionFailure(mapOf(
			"http://tv.example:8096" to listOf(RecommendedServerIssue.ServerUnreachable(TimeoutException())),
			"https://tv.example:8920" to listOf(RecommendedServerIssue.SlowResponse(5_000)),
		)) shouldBe ConnectionFailure.UNREACHABLE
		// An address that timed out has no version or product name either; that isn't a wrong address
		val timedOut = listOf(
			RecommendedServerIssue.ServerUnreachable(TimeoutException()),
			RecommendedServerIssue.MissingVersion,
			RecommendedServerIssue.InvalidProductName(null),
		)
		serverAdditionFailure(mapOf("https://192.0.2.1" to timedOut, "http://192.0.2.1:8096" to timedOut)) shouldBe
			ConnectionFailure.UNREACHABLE
		serverAdditionFailure(mapOf(
			"http://192.0.2.1" to listOf(RecommendedServerIssue.MissingSystemInfo(TimeoutException()), RecommendedServerIssue.MissingVersion),
		)) shouldBe ConnectionFailure.UNREACHABLE
	}

	test("a wrong path or a server that isn't Jellyfin asks to check the address") {
		serverAdditionFailure(mapOf(
			"http://tv.example/wrong" to listOf(RecommendedServerIssue.MissingSystemInfo(InvalidStatusException(404))),
		)) shouldBe ConnectionFailure.ADDRESS
		serverAdditionFailure(mapOf(
			"http://tv.example" to listOf(RecommendedServerIssue.InvalidProductName("Plex")),
		)) shouldBe ConnectionFailure.ADDRESS
	}

	test("certificate problems and server versions keep their own explanations") {
		serverAdditionFailure(mapOf(
			"https://tv.example" to listOf(RecommendedServerIssue.SecureConnectionFailed(SecureConnectionException())),
			"http://tv.example" to listOf(RecommendedServerIssue.ServerUnreachable(TimeoutException())),
		)) shouldBe ConnectionFailure.SECURE_CONNECTION
		serverAdditionFailure(mapOf(
			"http://tv.example" to listOf(RecommendedServerIssue.UnsupportedServerVersion(ServerVersion(10, 7, 0))),
		)) shouldBe ConnectionFailure.VERSION
	}

	test("A 12.x server reads as new enough, not too old") {
		// Jarvis runs Jellyfin 12.4.0; the SDK only flags servers older than its minimum or recommended version
		val version = ServerVersion.fromString("12.4.0")!!
		version shouldBe ServerVersion(12, 4, 0)
		(version >= Jellyfin.minimumVersion) shouldBe true
		(version >= Jellyfin.apiVersion) shouldBe true
		ServerVersion.fromString("12.4.0.0")!!.major shouldBe 12
	}

	test("HTTP answers map to the matching plain-language reason") {
		classifyConnectionFailure(InvalidStatusException(401)) shouldBe ConnectionFailure.SIGN_IN
		classifyConnectionFailure(InvalidStatusException(403)) shouldBe ConnectionFailure.PERMISSION
		classifyConnectionFailure(InvalidStatusException(429)) shouldBe ConnectionFailure.RATE_LIMIT
		classifyConnectionFailure(InvalidStatusException(502)) shouldBe ConnectionFailure.SERVER
		classifyConnectionFailure(IllegalStateException()) shouldBe ConnectionFailure.UNKNOWN
	}
})
