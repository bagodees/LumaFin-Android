package io.github.bagodees.lumafin.mobile.data

import android.content.Context
import io.github.bagodees.lumafin.mobile.ui.library.LibrarySort
import io.github.bagodees.lumafin.mobile.ui.theme.AccentColor
import java.util.UUID

/** The phone app's own settings, kept on the device. */
class AppSettings(context: Context) {
	private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

	/** Seerr's My Requests, Trending and Upcoming rows at the end of Home (needs SeerrFin on the server). */
	var seerrRows: Boolean
		get() = prefs.getBoolean("seerr_rows", true)
		set(value) = prefs.edit().putBoolean("seerr_rows", value).apply()

	/** Play the next episode when one ends. */
	var autoplayNext: Boolean
		get() = prefs.getBoolean("autoplay_next", true)
		set(value) = prefs.edit().putBoolean("autoplay_next", value).apply()

	/** Downloads wait for Wi-Fi instead of using mobile data. */
	var downloadWifiOnly: Boolean
		get() = prefs.getBoolean("download_wifi_only", true)
		set(value) = prefs.edit().putBoolean("download_wifi_only", value).apply()

	/** The quality picked for the last download, offered first next time. */
	var downloadQuality: DownloadQuality
		get() = runCatching { DownloadQuality.valueOf(prefs.getString("download_quality", null).orEmpty()) }.getOrDefault(DownloadQuality.ORIGINAL)
		set(value) = prefs.edit().putString("download_quality", value.name).apply()

	/** The accent color, chosen by each Jellyfin user on this device. */
	fun accent(userId: UUID): AccentColor =
		runCatching { AccentColor.valueOf(prefs.getString("accent_$userId", null).orEmpty()) }.getOrDefault(AccentColor.LUMAFIN)

	fun setAccent(userId: UUID, accent: AccentColor) = prefs.edit().putString("accent_$userId", accent.name).apply()

	/** Fits tonight: the last time choice in minutes (-1 for "Until"), and the "Until" time in minutes after midnight, per user. */
	fun fitsMinutes(userId: UUID) = prefs.getInt("fits_tonight_minutes_$userId", 60)
	fun setFitsMinutes(userId: UUID, minutes: Int) = prefs.edit().putInt("fits_tonight_minutes_$userId", minutes).apply()
	fun fitsUntil(userId: UUID) = prefs.getInt("fits_tonight_until_$userId", 23 * 60)
	fun setFitsUntil(userId: UUID, minutes: Int) = prefs.edit().putInt("fits_tonight_until_$userId", minutes).apply()

	/** The "Fits in an hour" Home row; off unless turned on. */
	var fitsRow: Boolean
		get() = prefs.getBoolean("fits_row", false)
		set(value) = prefs.edit().putBoolean("fits_row", value).apply()

	/** Set once someone has signed in on this device; until then sign-in is the guided first run. */
	var setupSeen: Boolean
		get() = prefs.getBoolean("setup_seen_v1", false)
		set(value) = prefs.edit().putBoolean("setup_seen_v1", value).apply()

	/** The sort a library opens on (TV #114), per user; A-Z until changed. */
	fun librarySort(userId: UUID): LibrarySort =
		runCatching { LibrarySort.valueOf(prefs.getString("library_sort_$userId", null).orEmpty()) }.getOrDefault(LibrarySort.NAME)

	fun setLibrarySort(userId: UUID, sort: LibrarySort) = prefs.edit().putString("library_sort_$userId", sort.name).apply()

	/** Theme music on movie and show pages (TV #99); off unless turned on. */
	var themeMusic: Boolean
		get() = prefs.getBoolean("theme_music", false)
		set(value) = prefs.edit().putBoolean("theme_music", value).apply()
}
