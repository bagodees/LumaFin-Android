package io.github.bagodees.lumafin.mobile.ui.home

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import java.nio.file.Files
import java.util.UUID

class HomeCacheTests : FunSpec({
	val dir = Files.createTempDirectory("home").toFile()
	val cache = HomeCache(dir)
	val server = "https://jellyfin.example"
	val sam = UUID.nameUUIDFromBytes("Sam".toByteArray())
	val alex = UUID.nameUUIDFromBytes("Alex".toByteArray())
	fun item(name: String) = BaseItemDto(id = UUID.nameUUIDFromBytes(name.toByteArray()), name = name, type = BaseItemKind.MOVIE)
	afterSpec { dir.deleteRecursively() }

	test("rows come back as they were saved, in order") {
		val rows = listOf(
			HomeRow.Items("Continue Watching", listOf(item("Spring"), item("Sintel")), landscape = true),
			HomeRow.Items("Recently Added Movies", listOf(item("Tears of Steel")), landscape = false),
		)
		cache.write(server, sam, rows)
		cache.read(server, sam) shouldBe rows
	}

	test("each user and server has their own copy") {
		cache.write(server, sam, listOf(HomeRow.Items("Next Up", listOf(item("Pioneer One")), landscape = true)))
		cache.read(server, alex).shouldBeEmpty()
		cache.read("https://other.example", sam).shouldBeEmpty()
	}

	test("signing out deletes that user's copy only") {
		cache.write(server, sam, listOf(HomeRow.Items("Next Up", listOf(item("Pioneer One")), landscape = true)))
		cache.write(server, alex, listOf(HomeRow.Items("Next Up", listOf(item("Spring")), landscape = true)))
		HomeCache.forget(dir, server, sam)
		cache.read(server, sam).shouldBeEmpty()
		cache.read(server, alex).size shouldBe 1
	}

	test("a damaged file reads as nothing saved") {
		cache.write(server, sam, listOf(HomeRow.Items("Next Up", listOf(item("Pioneer One")), landscape = true)))
		dir.listFiles()!!.forEach { it.writeText("{not json") }
		cache.read(server, sam).shouldBeEmpty()
	}
})
