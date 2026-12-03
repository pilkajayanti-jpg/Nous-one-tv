package com.example.util

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory

object VideoStreamHelper {
    const val STREAM_STUDIO_UTAMA_HLS = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8"
    const val STREAM_BISNIS_HLS = "https://test-streams.mux.dev/pts_shift/master.m3u8"
    const val STREAM_PARLEMEN_HLS = "https://devstreaming-cdn.apple.com/videos/streaming/examples/img_bipbop_adv_example_fmp4/master.m3u8"
    const val STREAM_SINTEL_MP4 = "https://media.w3.org/2010/05/sintel/trailer.mp4"
    const val STREAM_BUNNY_MP4 = "https://media.w3.org/2010/05/bunny/trailer.mp4"
    const val STREAM_BUNNY_MOVIE_MP4 = "https://media.w3.org/2010/05/bunny/movie.mp4"

    const val FALLBACK_STREAM_URL = STREAM_STUDIO_UTAMA_HLS

    fun resolvePlayableUrl(rawUrl: String?): String {
        val trimmed = rawUrl?.trim().orEmpty()
        if (trimmed.isBlank()) return ""
        if (trimmed.contains("gtv-videos-bucket/sample/", ignoreCase = true)) {
            return when {
                trimmed.contains("ForBiggerBlazes", ignoreCase = true) -> STREAM_SINTEL_MP4
                trimmed.contains("ForBiggerEscapes", ignoreCase = true) -> STREAM_BUNNY_MP4
                trimmed.contains("ForBiggerJoy", ignoreCase = true) -> STREAM_BUNNY_MOVIE_MP4
                trimmed.contains("ForBiggerFun", ignoreCase = true) -> STREAM_PARLEMEN_HLS
                else -> FALLBACK_STREAM_URL
            }
        }
        return trimmed
    }

    fun resolveOptionalPlayableUrl(rawUrl: String?): String? {
        val resolved = resolvePlayableUrl(rawUrl)
        return resolved.ifBlank { null }
    }

    @OptIn(UnstableApi::class)
    fun buildResilientExoPlayer(
        context: Context,
        repeatMode: Int = Player.REPEAT_MODE_ONE,
        playWhenReady: Boolean = true
    ): ExoPlayer {
        val httpFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(15_000)
            .setUserAgent("NousOneTV/1.0 (Android; Media3)")

        val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)

        return ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .build()
            .apply {
                this.repeatMode = repeatMode
                this.playWhenReady = playWhenReady
            }
    }
}
