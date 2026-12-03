package com.example.twoaccmess.live.playback

import android.content.Context
import android.util.Log
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.util.Util
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.example.twoaccmess.live.data.AppSettings
import com.example.twoaccmess.live.data.QualityPreset
import com.example.twoaccmess.live.source.SourceType
import com.example.twoaccmess.live.source.StreamSource

/**
 * Tạo ExoPlayer đã tinh chỉnh cho 4 luồng đồng thời trên Galaxy S21 Ultra 5G:
 * buffer nhỏ, ưu tiên H.264, giới hạn độ phân giải/FPS/bitrate theo preset.
 */
class PlayerFactory(private val context: Context) {

    fun create(settings: AppSettings): ExoPlayer {
        val renderersFactory = DefaultRenderersFactory(context)
            .setEnableDecoderFallback(true)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF)

        val dataSourceFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(userAgent())
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(15_000)
            .setAllowCrossProtocolRedirects(true)

        val mediaSourceFactory = DefaultMediaSourceFactory(context)
            .setDataSourceFactory(dataSourceFactory)

        // Buffer nhỏ để 4 luồng không chiếm quá nhiều RAM; ưu tiên độ trễ thấp cho livestream.
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(6_000, 24_000, 1_000, 3_000)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val trackSelector = DefaultTrackSelector(context).apply {
            setParameters(buildTrackSelectionParameters(settings))
        }

        return ExoPlayer.Builder(context, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .setTrackSelector(trackSelector)
            .setHandleAudioBecomingNoisy(true)
            .build()
    }

    fun buildTrackSelectionParameters(settings: AppSettings): TrackSelectionParameters {
        val preset = settings.effectivePreset()
        val builder = TrackSelectionParameters.Builder()
        if (preset.maxHeightPx != null) {
            val height = preset.maxHeightPx
            val width = height * 16 / 9
            builder.setMaxVideoSize(width, height)
        }
        preset.maxBitrateBps?.let { builder.setMaxVideoBitrate(it) }
        preset.maxFrameRate?.let { builder.setMaxVideoFrameRate(it) }
        // Ưu tiên H.264/AVC: decoder phổ biến nhất, ít tốn pin khi giải mã 4 luồng.
        builder.setPreferredVideoMimeType(MimeTypes.VIDEO_H264)
        return builder.build()
    }

    fun mediaItem(source: StreamSource): MediaItem = MediaItem.Builder()
        .setUri(source.url)
        .setMimeType(mimeTypeOf(source.type))
        .setMediaId(source.url)
        .build()

    private fun mimeTypeOf(type: SourceType): String = when (type) {
        SourceType.DASH -> MimeTypes.APPLICATION_MPD
        // Bốn loại WebView không bao giờ tạo MediaItem; dự phòng M3U8 cho đủ nhánh.
        else -> MimeTypes.APPLICATION_M3U8
    }

    private fun userAgent(): String = runCatching {
        Util.getUserAgent(context, "LiveQuad")
    }.getOrDefault("LiveQuad/1.0 (Android)")

    fun logReconnect(index: Int, attempt: Int, message: String) {
        Log.w(TAG, "Reconnect slot ${index + 1} lần $attempt sau lỗi: $message")
    }

    companion object {
        private const val TAG = "LiveQuadPlayer"

        /** Preset mặc định cho Galaxy S21 Ultra 5G khi chưa có cấu hình người dùng. */
        val GALAXY_S21_ULTRA_PRESET: AppSettings = AppSettings(
            qualityPreset = QualityPreset.P360,
            autoReconnect = true,
            autoSaveSlots = true,
            dataSaverMode = false,
            singleAudioOnly = true,
        )
    }
}
