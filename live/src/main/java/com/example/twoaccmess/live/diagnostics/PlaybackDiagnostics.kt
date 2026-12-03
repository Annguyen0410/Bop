package com.example.twoaccmess.live.diagnostics

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class SlotDiagnostics(
    val droppedFrames: Long = 0,
    val decoderErrors: Int = 0,
    val rebufferCount: Int = 0,
    val lastError: String? = null,
    val videoMimeType: String? = null,
    val audioMimeType: String? = null,
    val width: Int = 0,
    val height: Int = 0,
) {
    val hasIssues: Boolean
        get() = droppedFrames > 0 || decoderErrors > 0 || lastError != null
}

/** Bộ đếm chẩn đoán theo từng ô, không phụ thuộc Android để unit test được. */
class PlaybackDiagnostics {

    private val _slots = MutableStateFlow<Map<Int, SlotDiagnostics>>(emptyMap())
    val slots: StateFlow<Map<Int, SlotDiagnostics>> = _slots.asStateFlow()

    fun slot(index: Int): SlotDiagnostics = _slots.value[index] ?: SlotDiagnostics()

    fun addDroppedFrames(index: Int, frames: Long) {
        update(index) { it.copy(droppedFrames = it.droppedFrames + frames) }
    }

    fun recordRebuffer(index: Int) {
        update(index) { it.copy(rebufferCount = it.rebufferCount + 1) }
    }

    fun recordDecoderError(index: Int, message: String) {
        update(index) {
            it.copy(
                decoderErrors = it.decoderErrors + 1,
                lastError = message,
            )
        }
    }

    fun recordError(index: Int, message: String) {
        update(index) { it.copy(lastError = message) }
    }

    fun recordTrackFormats(
        index: Int,
        videoMimeType: String?,
        audioMimeType: String?,
        width: Int,
        height: Int,
    ) {
        update(index) {
            it.copy(
                videoMimeType = videoMimeType ?: it.videoMimeType,
                audioMimeType = audioMimeType ?: it.audioMimeType,
                width = if (width > 0) width else it.width,
                height = if (height > 0) height else it.height,
            )
        }
    }

    fun clear(index: Int) {
        _slots.update { it - index }
    }

    fun clearAll() {
        _slots.value = emptyMap()
    }

    private fun update(index: Int, transform: (SlotDiagnostics) -> SlotDiagnostics) {
        _slots.update { current ->
            current + (index to transform(current[index] ?: SlotDiagnostics()))
        }
    }
}
