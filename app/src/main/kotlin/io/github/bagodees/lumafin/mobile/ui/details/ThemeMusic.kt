package io.github.bagodees.lumafin.mobile.ui.details

import android.content.Context
import android.media.AudioManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import io.github.bagodees.lumafin.mobile.LumaFinApplication
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.api.client.extensions.audioApi
import org.jellyfin.sdk.api.client.extensions.libraryApi
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import timber.log.Timber

/** Theme music volume: quiet, under the page rather than over it. */
private const val THEME_VOLUME = 0.35f

/**
 * Theme music (TV #99) plays only when it's turned on, on a movie's or show's own page, and never over
 * other audio or while a title plays on another screen.
 */
fun playsThemeMusic(enabled: Boolean, kind: BaseItemKind?, otherAudioPlaying: Boolean, casting: Boolean) =
	enabled && kind in setOf(BaseItemKind.MOVIE, BaseItemKind.SERIES) && !otherAudioPlaying && !casting

/**
 * Plays the title's theme song from the server while its page is open, once, quietly. It stops when the
 * page closes or the app goes to the background. It takes no audio focus, so it never pauses other apps,
 * and it reports nothing to the server, so nothing is marked played or resumed.
 */
@Composable
fun ThemeMusic(application: LumaFinApplication, item: BaseItemDto) {
	val context = LocalContext.current
	val api = application.sessions.api ?: return
	var player by remember { mutableStateOf<ExoPlayer?>(null) }

	LaunchedEffect(item.id) {
		val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
		if (!playsThemeMusic(application.settings.themeMusic, item.type, audio.isMusicActive, application.cast.state.value != null)) return@LaunchedEffect
		val song = try {
			withContext(Dispatchers.IO) { api.libraryApi.getThemeSongs(item.id, inheritFromParent = true).content.items.firstOrNull() }
		} catch (error: CancellationException) {
			throw error
		} catch (error: Exception) {
			Timber.d(error, "No theme music")
			null
		} ?: return@LaunchedEffect
		val url = api.audioApi.getAudioStreamUrl(song.id, static = true)
		player = ExoPlayer.Builder(context).build().apply {
			setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(), false)
			volume = THEME_VOLUME
			setMediaItem(MediaItem.fromUri(url))
			prepare()
			playWhenReady = true
		}
	}

	// Stops with the page, and pauses while the app is in the background
	val lifecycle = LocalLifecycleOwner.current.lifecycle
	DisposableEffect(lifecycle, player) {
		// This effect's own player: by the time it's disposed the state may already hold a newer one
		val current = player
		val observer = LifecycleEventObserver { _, event ->
			if (event == Lifecycle.Event.ON_STOP) current?.pause()
		}
		lifecycle.addObserver(observer)
		onDispose {
			lifecycle.removeObserver(observer)
			current?.release()
		}
	}
}
