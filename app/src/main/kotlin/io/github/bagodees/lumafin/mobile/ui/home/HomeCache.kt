package io.github.bagodees.lumafin.mobile.ui.home

import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.jellyfin.sdk.model.api.BaseItemDto
import timber.log.Timber
import java.io.File
import java.util.UUID

/**
 * The last Home rows each user saw, kept in the app's cache folder so Home fills in at once on the next
 * start while fresh rows load. Only library rows are kept (no Seerr), and a user's copy is deleted when
 * they sign out.
 */
class HomeCache(private val dir: File) {
	private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }
	private val items = ListSerializer(BaseItemDto.serializer())

	fun read(serverUrl: String, userId: UUID): List<HomeRow.Items> = runCatching {
		val file = file(dir, serverUrl, userId).takeIf { it.exists() } ?: return emptyList()
		json.parseToJsonElement(file.readText()).jsonArray.map { row ->
			val fields = row.jsonObject
			HomeRow.Items(
				title = fields.getValue("title").jsonPrimitive.content,
				items = json.decodeFromJsonElement(items, fields.getValue("items")),
				landscape = fields.getValue("landscape").jsonPrimitive.boolean,
			)
		}
	}.onFailure { Timber.w(it, "Couldn't read the saved Home") }.getOrDefault(emptyList())

	fun write(serverUrl: String, userId: UUID, rows: List<HomeRow.Items>) {
		runCatching {
			val data: JsonArray = buildJsonArray {
				rows.forEach { row ->
					add(buildJsonObject {
						put("title", row.title)
						put("landscape", row.landscape)
						put("items", json.encodeToJsonElement(items, row.items))
					})
				}
			}
			dir.mkdirs()
			file(dir, serverUrl, userId).writeText(data.toString())
		}.onFailure { Timber.w(it, "Couldn't save Home") }
	}

	companion object {
		private fun file(dir: File, serverUrl: String, userId: UUID) =
			File(dir, "home_${UUID.nameUUIDFromBytes("$serverUrl|$userId".toByteArray())}.json")

		/** Deletes a user's saved Home, when they sign out. */
		fun forget(dir: File, serverUrl: String, userId: UUID) {
			file(dir, serverUrl, userId).delete()
		}

		fun dirFor(cacheDir: File) = File(cacheDir, "home")
	}
}
