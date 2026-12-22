package io.github.bagodees.lumafin.mobile.data

import android.media.MediaCodecList
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.mediaInfoApi
import org.jellyfin.sdk.api.client.extensions.videosApi
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.CodecType
import org.jellyfin.sdk.model.api.DlnaProfileType
import org.jellyfin.sdk.model.api.ProfileConditionValue
import org.jellyfin.sdk.model.api.EncodingContext
import org.jellyfin.sdk.model.api.MediaProtocol
import org.jellyfin.sdk.model.api.MediaStreamProtocol
import org.jellyfin.sdk.model.api.MediaStreamType
import org.jellyfin.sdk.model.api.PlayMethod
import org.jellyfin.sdk.model.api.PlaybackInfoDto
import org.jellyfin.sdk.model.api.SubtitleDeliveryMethod
import org.jellyfin.sdk.model.deviceprofile.DeviceProfileBuilder
import org.jellyfin.sdk.model.deviceprofile.buildDeviceProfile
import java.util.Locale

/** What to play and how the server is sending it. */
data class PlaybackSource(
	val url: String,
	val playSessionId: String?,
	val mediaSourceId: String?,
	val method: PlayMethod,
	/** Subtitle files the player loads alongside the video: url, language, title, mime type. */
	val externalSubtitles: List<ExternalSubtitle>,
)

data class ExternalSubtitle(val url: String, val language: String?, val label: String, val mimeType: String)

private val audioCodecs = arrayOf("aac", "mp3", "mp2", "ac3", "eac3", "dts", "truehd", "mlp", "flac", "alac", "opus", "vorbis", "pcm_s16le", "pcm_s24le")

/** Whether a decoder handles 10-bit HEVC (HDR and most Dolby Vision files). */
private fun hasHevcMain10() = runCatching {
	MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.filter { !it.isEncoder }.any { codec ->
		codec.supportedTypes.any { it.equals("video/hevc", ignoreCase = true) } &&
			codec.getCapabilitiesForType("video/hevc").profileLevels.any { it.profile == android.media.MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10 }
	}
}.getOrDefault(false)

private fun hasDecoder(mime: String) = runCatching {
	MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.any { !it.isEncoder && it.supportedTypes.any { type -> type.equals(mime, ignoreCase = true) } }
}.getOrDefault(false)

/**
 * What this phone or tablet can play as is. Video the device can't decode is converted by the
 * server; audio is decoded in the app (with the FFmpeg decoder), so surround tracks play everywhere.
 */
fun phoneDeviceProfile(maxBitrate: Int) = buildDeviceProfile {
	val videoCodecs = listOfNotNull(
		"h264",
		if (hasDecoder("video/hevc")) "hevc" else null,
		if (hasDecoder("video/x-vnd.on2.vp9")) "vp9" else null,
		if (hasDecoder("video/av01")) "av1" else null,
		"mpeg4",
	).toTypedArray()

	name = "LumaFin for Android"
	maxStaticBitrate = maxBitrate
	maxStreamingBitrate = maxBitrate

	transcodingProfile {
		type = DlnaProfileType.VIDEO
		context = EncodingContext.STREAMING
		container = "ts"
		protocol = MediaStreamProtocol.HLS
		videoCodec(*listOfNotNull(if ("hevc" in videoCodecs) "hevc" else null, "h264").toTypedArray())
		audioCodec("aac", "mp3", "ac3", "eac3")
		copyTimestamps = false
		enableSubtitlesInManifest = true
	}

	directPlayProfile {
		type = DlnaProfileType.VIDEO
		container("mp4", "m4v", "mkv", "webm", "mov", "ts", "avi")
		videoCodec(*videoCodecs)
		audioCodec(*audioCodecs)
	}

	directPlayProfile {
		type = DlnaProfileType.AUDIO
		audioCodec(*audioCodecs)
	}

	// 10-bit HEVC only where a decoder supports it; otherwise the server converts it
	if ("hevc" in videoCodecs && !hasHevcMain10()) codecProfile {
		type = CodecType.VIDEO
		codec = "hevc"
		conditions {
			ProfileConditionValue.VIDEO_PROFILE inCollection listOf("main")
		}
	}

	// Text subtitles load as files; picture subtitles are burned in by the server
	subtitleProfile("vtt", embedded = true, hls = true, external = true)
	subtitleProfile("webvtt", embedded = true, hls = true, external = true)
	subtitleProfile("srt", embedded = true, external = true)
	subtitleProfile("subrip", embedded = true, external = true)
	subtitleProfile("ttml", embedded = true, external = true)
	subtitleProfile("ass", embedded = true, encode = true)
	subtitleProfile("ssa", embedded = true, encode = true)
	subtitleProfile("pgs", embedded = true, encode = true)
	subtitleProfile("pgssub", embedded = true, encode = true)
	subtitleProfile("dvdsub", encode = true)
	subtitleProfile("dvbsub", encode = true)
}

/** Asks the server how to play [item] on this device; [convert] asks for a converted stream when playing it as is failed. */
suspend fun ApiClient.playbackSource(item: BaseItemDto, maxBitrate: Int = 40_000_000, convert: Boolean = false): PlaybackSource? {
	val info = mediaInfoApi.getPostedPlaybackInfo(
		itemId = item.id,
		data = PlaybackInfoDto(
			deviceProfile = phoneDeviceProfile(maxBitrate),
			maxStreamingBitrate = maxBitrate,
			enableDirectPlay = !convert,
			enableDirectStream = !convert,
			enableTranscoding = true,
			allowVideoStreamCopy = true,
			allowAudioStreamCopy = true,
			autoOpenLiveStream = false,
		),
	).content
	val source = info.mediaSources.firstOrNull { it.protocol == MediaProtocol.FILE && !it.isRemote } ?: info.mediaSources.firstOrNull() ?: return null
	val streams = source.mediaStreams.orEmpty()
		.filter { it.type == MediaStreamType.SUBTITLE && it.deliveryMethod == SubtitleDeliveryMethod.EXTERNAL && it.deliveryUrl != null }
	val names = subtitleTracks(streams.map { SubtitleInfo(it.language, it.title, it.displayTitle) })
	val subtitles = streams.zip(names) { stream, name ->
		val format = if (stream.deliveryUrl?.endsWith(".srt", true) == true || stream.codec.equals("subrip", true) || stream.codec.equals("srt", true)) "srt" else "vtt"
		ExternalSubtitle(
			// The server gives each subtitle file's address in the stream list
			url = createUrl(stream.deliveryUrl!!, ignorePathParameters = true),
			language = name.language,
			label = name.label,
			mimeType = if (format == "srt") "application/x-subrip" else "text/vtt",
		)
	}
	return when {
		source.supportsDirectPlay -> PlaybackSource(
			url = videosApi.getVideoStreamUrl(itemId = item.id, container = source.container, mediaSourceId = source.id, static = true, tag = source.eTag),
			playSessionId = info.playSessionId,
			mediaSourceId = source.id,
			method = PlayMethod.DIRECT_PLAY,
			externalSubtitles = subtitles,
		)
		source.transcodingUrl != null -> PlaybackSource(
			url = createUrl(source.transcodingUrl!!, ignorePathParameters = true),
			playSessionId = info.playSessionId,
			mediaSourceId = source.id,
			method = if (source.supportsDirectStream) PlayMethod.DIRECT_STREAM else PlayMethod.TRANSCODE,
			externalSubtitles = subtitles,
		)
		else -> null
	}
}

/** One subtitle format and every way this app can take it. */
private fun DeviceProfileBuilder.subtitleProfile(
	format: String,
	embedded: Boolean = false,
	external: Boolean = false,
	hls: Boolean = false,
	encode: Boolean = false,
) {
	if (embedded) subtitleProfile(format, SubtitleDeliveryMethod.EMBED)
	if (external) subtitleProfile(format, SubtitleDeliveryMethod.EXTERNAL)
	if (hls) subtitleProfile(format, SubtitleDeliveryMethod.HLS)
	if (encode) subtitleProfile(format, SubtitleDeliveryMethod.ENCODE)
}

/** A subtitle track as the server describes it: language code, its own title ("UK", "SDH") and display title. */
data class SubtitleInfo(val language: String?, val title: String?, val displayTitle: String?)

/** How a subtitle track is named in the player's menu. [language] is left out when [label] must show instead. */
data class SubtitleTrack(val language: String?, val label: String)

/** "English (UK)" from "eng" and "UK"; the language alone without a title; the title or display title without a language. */
fun subtitleName(info: SubtitleInfo): String {
	val code = info.language?.takeIf { it.isNotBlank() && !it.equals("und", true) }
	val language = code?.let { Locale.forLanguageTag(twoLetter(it)).getDisplayLanguage(Locale.getDefault()) }?.takeIf { it.isNotBlank() && !it.equals(code, true) }
	val title = info.title?.takeIf { it.isNotBlank() && !it.equals(language, true) }
	return when {
		language != null && title != null -> "$language ($title)"
		language != null -> language
		title != null -> title
		else -> info.displayTitle?.takeIf { it.isNotBlank() } ?: code ?: "Subtitles"
	}
}

/**
 * Names for the player's subtitle menu. The player shows a track's language when it has one and ignores
 * its label, so two English tracks would both read "English". Tracks that share a language therefore go
 * without it and show their own name ("English", "English (UK)"); a name still shared gets a number.
 */
fun subtitleTracks(infos: List<SubtitleInfo>): List<SubtitleTrack> {
	val names = infos.map(::subtitleName)
	val shared = infos.groupingBy { it.language?.lowercase() }.eachCount()
	val seen = mutableMapOf<String, Int>()
	val total = names.groupingBy { it }.eachCount()
	return infos.mapIndexed { i, info ->
		val name = names[i]
		val label = if ((total[name] ?: 0) > 1) "$name ${seen.merge(name, 1, Int::plus)}" else name
		val alone = info.language != null && (shared[info.language.lowercase()] ?: 0) <= 1
		SubtitleTrack(language = if (alone) info.language else null, label = label)
	}
}

/** The servers send three-letter codes (both "fra" and "fre"); Locale names two-letter ones most reliably. */
private val threeToTwo: Map<String, String> by lazy {
	Locale.getISOLanguages().associateBy { runCatching { Locale(it).isO3Language }.getOrDefault(it) } + mapOf(
		"alb" to "sq", "arm" to "hy", "baq" to "eu", "bur" to "my", "chi" to "zh", "cze" to "cs", "dut" to "nl",
		"fre" to "fr", "geo" to "ka", "ger" to "de", "gre" to "el", "ice" to "is", "mac" to "mk", "mao" to "mi",
		"may" to "ms", "per" to "fa", "rum" to "ro", "slo" to "sk", "tib" to "bo", "wel" to "cy",
	)
}

private fun twoLetter(code: String) = if (code.length == 3) threeToTwo[code.lowercase()] ?: code else code
