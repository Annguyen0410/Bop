package com.example.twoaccmess.live.playback

import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import com.example.twoaccmess.live.data.AppSettings
import com.example.twoaccmess.live.diagnostics.PlaybackDiagnostics
import com.example.twoaccmess.live.source.StreamSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class NativePlaybackStatus {
    IDLE,
    BUFFERING,
    PLAYING,
    PAUSED,
    ENDED,
    STOPPED,
    RETRYING,
    ERROR,
}

/** Trạng thái của một player native (HLS/DASH). WebView có trạng thái riêng. */
data class NativeSlotState(
    val status: NativePlaybackStatus = NativePlaybackStatus.IDLE,
    val errorMessage: String? = null,
    val reconnectAttempt: Int = 0,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    /** Tăng mỗi lần player được tạo lại, giúp Compose gắn lại SurfaceView. */
    val attachmentId: Long = 0L,
) {
    val isActive: Boolean
        get() = status == NativePlaybackStatus.PLAYING || status == NativePlaybackStatus.BUFFERING

    val hasSurface: Boolean
        get() = videoWidth > 0 && videoHeight > 0
}

/**
 * Hợp đồng mà ViewModel dùng để điều khiển playback.
 * Nhờ interface này, ViewModel không phụ thuộc Android/Media3 và có thể unit test trên JVM.
 */
interface PlaybackEngine {
    val states: StateFlow<Map<Int, NativeSlotState>>

    fun attach(index: Int, source: StreamSource, settings: AppSettings)

    fun detach(index: Int)

    fun play(index: Int)

    fun pause(index: Int)

    fun retry(index: Int)

    fun setAudibleSlots(indices: Set<Int>)

    fun setVolume(index: Int, volume: Float)

    fun stopAll()

    fun updateSettings(settings: AppSettings)

    fun release()
}

/**
 * Quản lý đúng tối đa 4 ExoPlayer, mỗi ô một player độc lập.
 * Mọi thao tác player diễn ra trên main thread; không tạo player trong Composable.
 */
class QuadPlayerManager(
    context: android.content.Context,
    private val playerFactory: PlayerFactory = PlayerFactory(context.applicationContext),
    private val diagnostics: PlaybackDiagnostics = PlaybackDiagnostics(),
    private val audioController: AudioController = AudioController(),
    private val reconnectPolicy: ReconnectPolicy = ReconnectPolicy(),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) : PlaybackEngine {

    private val players = LinkedHashMap<Int, ExoPlayer>()
    private val sources = LinkedHashMap<Int, StreamSource>()
    private val reconnectJobs = mutableMapOf<Int, Job>()
    private val volumes = mutableMapOf<Int, Float>()
    private var audibleSlots: Set<Int> = emptySet()
    private var currentSettings = AppSettings()
    private var attachmentCounter = 0L
    private var released = false

    private val _states = MutableStateFlow<Map<Int, NativeSlotState>>(emptyMap())
    override val states: StateFlow<Map<Int, NativeSlotState>> = _states.asStateFlow()

    val activePlayerCount: Int
        get() = players.size

    fun playerAt(index: Int): ExoPlayer? = players[index]

    override fun attach(index: Int, source: StreamSource, settings: AppSettings) {
        if (released) return
        currentSettings = settings
        if (!source.type.isNative) {
            detach(index)
            return
        }
        detach(index)
        val player = playerFactory.create(settings)
        attachmentCounter += 1
        players[index] = player
        sources[index] = source
        volumes[index] = volumes[index] ?: 1f

        player.addListener(playerListener(index))
        player.addAnalyticsListener(analyticsListener(index))

        updateState(index) {
            NativeSlotState(
                status = NativePlaybackStatus.BUFFERING,
                attachmentId = attachmentCounter,
                videoWidth = it.videoWidth,
                videoHeight = it.videoHeight,
            )
        }

        player.setMediaItem(playerFactory.mediaItem(source))
        player.prepare()
        player.playWhenReady = true
        applyVolumes()
    }

    override fun detach(index: Int) {
        reconnectJobs.remove(index)?.cancel()
        sources.remove(index)
        val player = players.remove(index) ?: run {
            _states.update { it - index }
            return
        }
        player.removeListener(playerListener(index))
        player.release()
        _states.update { it - index }
        diagnostics.clear(index)
        if (audibleSlots.contains(index)) {
            audibleSlots = audibleSlots - index
        }
    }

    override fun play(index: Int) {
        val player = players[index] ?: return
        if (player.playbackState == Player.STATE_IDLE) {
            prepareFromSource(index)
            return
        }
        player.playWhenReady = true
        updateState(index) { it.copy(status = NativePlaybackStatus.BUFFERING, errorMessage = null) }
    }

    override fun pause(index: Int) {
        val player = players[index] ?: return
        player.playWhenReady = false
        updateState(index) { it.copy(status = NativePlaybackStatus.PAUSED) }
    }

    override fun retry(index: Int) {
        reconnectJobs.remove(index)?.cancel()
        updateState(index) { it.copy(reconnectAttempt = 0, errorMessage = null) }
        prepareFromSource(index)
    }

    override fun setAudibleSlots(indices: Set<Int>) {
        audibleSlots = indices.filter { players.containsKey(it) }.toSet()
        applyVolumes()
    }

    override fun setVolume(index: Int, volume: Float) {
        volumes[index] = volume.coerceIn(0f, 1f)
        applyVolumes()
    }

    fun volumeOf(index: Int): Float = volumes[index] ?: 1f

    override fun stopAll() {
        audibleSlots = emptySet()
        players.forEach { (index, player) ->
            reconnectJobs.remove(index)?.cancel()
            player.playWhenReady = false
            player.pause()
            updateState(index) { it.copy(status = NativePlaybackStatus.STOPPED) }
        }
        applyVolumes()
    }

    override fun updateSettings(settings: AppSettings) {
        val presetChanged = settings.effectivePreset() != currentSettings.effectivePreset()
        currentSettings = settings
        if (!presetChanged) return
        // Đổi preset chất lượng cần dựng lại track selector: tạo lại player đang có nguồn.
        // Dùng snapshot vì attach() thay đổi chính map sources.
        sources.entries.toList().forEach { (index, source) ->
            attach(index, source, settings)
        }
    }

    override fun release() {
        released = true
        reconnectJobs.values.forEach { it.cancel() }
        reconnectJobs.clear()
        players.values.forEach { player ->
            player.stop()
            player.release()
        }
        players.clear()
        sources.clear()
        scope.cancel()
        _states.value = emptyMap()
    }

    private fun prepareFromSource(index: Int) {
        val player = players[index] ?: return
        val source = sources[index] ?: return
        player.stop()
        player.clearMediaItems()
        player.setMediaItem(playerFactory.mediaItem(source))
        player.prepare()
        player.playWhenReady = true
        updateState(index) { it.copy(status = NativePlaybackStatus.BUFFERING) }
    }

    private fun applyVolumes() {
        players.forEach { (index, player) ->
            val audible = audibleSlots.contains(index)
            player.volume = if (audible) volumes[index] ?: 1f else 0f
        }
    }

    private fun playerListener(index: Int) = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            val current = _states.value[index] ?: NativeSlotState()
            val status = when (playbackState) {
                Player.STATE_IDLE -> if (current.status == NativePlaybackStatus.ERROR) {
                    NativePlaybackStatus.ERROR
                } else {
                    NativePlaybackStatus.IDLE
                }
                Player.STATE_BUFFERING -> if (current.status == NativePlaybackStatus.RETRYING) {
                    NativePlaybackStatus.RETRYING
                } else {
                    NativePlaybackStatus.BUFFERING
                }
                Player.STATE_READY -> if (players[index]?.isPlaying == true) {
                    NativePlaybackStatus.PLAYING
                } else {
                    NativePlaybackStatus.PAUSED
                }
                Player.STATE_ENDED -> NativePlaybackStatus.ENDED
                else -> current.status
            }
            updateState(index) { it.copy(status = status) }
            if (playbackState == Player.STATE_BUFFERING) {
                diagnostics.recordRebuffer(index)
            }
            refreshTrackInfo(index)
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (players[index]?.playbackState != Player.STATE_READY) return
            updateState(index) {
                it.copy(status = if (isPlaying) NativePlaybackStatus.PLAYING else NativePlaybackStatus.PAUSED)
            }
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            updateState(index) {
                it.copy(videoWidth = videoSize.width, videoHeight = videoSize.height)
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            handlePlayerError(index, error)
        }

        override fun onTracksChanged(tracks: androidx.media3.common.Tracks) {
            refreshTrackInfo(index)
        }
    }

    private fun analyticsListener(index: Int) = object : AnalyticsListener {
        override fun onDroppedVideoFrames(eventTime: AnalyticsListener.EventTime, droppedFrames: Int, elapsedMs: Long) {
            diagnostics.addDroppedFrames(index, droppedFrames.toLong())
        }
    }

    private fun refreshTrackInfo(index: Int) {
        val player = players[index] ?: return
        val tracks = player.currentTracks
        var videoMime: String? = null
        var audioMime: String? = null
        var width = 0
        var height = 0
        tracks.groups.forEach { group ->
            if (!group.isSelected) return@forEach
            for (trackIndex in 0 until group.length) {
                val format = group.getTrackFormat(trackIndex)
                when {
                    androidx.media3.common.MimeTypes.isVideo(format.sampleMimeType) -> {
                        videoMime = format.sampleMimeType
                        width = format.width ?: width
                        height = format.height ?: height
                    }
                    androidx.media3.common.MimeTypes.isAudio(format.sampleMimeType) -> {
                        audioMime = format.sampleMimeType
                    }
                }
            }
        }
        diagnostics.recordTrackFormats(index, videoMime, audioMime, width, height)
        if (width > 0 && height > 0) {
            updateState(index) { it.copy(videoWidth = width, videoHeight = height) }
        }
    }

    private fun handlePlayerError(index: Int, error: PlaybackException) {
        val decoderFailure = error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
            error.errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED ||
            error.errorCode == PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED
        val message = buildString {
            append(error.errorCodeName)
            error.cause?.message?.let { append(" · ").append(it) }
        }
        if (decoderFailure) {
            diagnostics.recordDecoderError(index, message)
        } else {
            diagnostics.recordError(index, message)
        }

        val state = _states.value[index] ?: NativeSlotState()
        val nextAttempt = state.reconnectAttempt + 1
        val canRetry = reconnectPolicy.shouldRetry(
            attempt = nextAttempt,
            maxAttempts = currentSettings.reconnectMaxAttempts,
            autoReconnect = currentSettings.autoReconnect,
        ) && !released

        if (!canRetry) {
            updateState(index) {
                it.copy(
                    status = NativePlaybackStatus.ERROR,
                    errorMessage = message,
                    reconnectAttempt = nextAttempt,
                )
            }
            return
        }

        updateState(index) {
            it.copy(
                status = NativePlaybackStatus.RETRYING,
                errorMessage = message,
                reconnectAttempt = nextAttempt,
            )
        }
        reconnectJobs.remove(index)?.cancel()
        reconnectJobs[index] = scope.launch {
            delay(reconnectPolicy.delayFor(nextAttempt))
            if (!released && players.containsKey(index)) {
                playerFactory.logReconnect(index, nextAttempt, message)
                prepareFromSource(index)
            }
        }
    }

    private fun updateState(index: Int, transform: (NativeSlotState) -> NativeSlotState) {
        _states.update { current ->
            val state = current[index] ?: NativeSlotState()
            current + (index to transform(state))
        }
    }
}
