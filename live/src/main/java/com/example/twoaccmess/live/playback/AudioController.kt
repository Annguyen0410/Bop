package com.example.twoaccmess.live.playback

/**
 * Quy tắc chọn nguồn âm thanh. Tách khỏi ExoPlayer để kiểm thử trên JVM.
 *
 * Mặc định chỉ một ô có âm thanh. Khi người dùng tắt "chỉ một nguồn âm thanh",
 * nhiều ô có thể cùng nghe, nhưng mỗi ô vẫn có volume riêng.
 */
class AudioController {

    fun toggle(current: Set<Int>, index: Int, singleAudioOnly: Boolean): Set<Int> {
        if (current.contains(index)) return current - index
        return if (singleAudioOnly) setOf(index) else current + index
    }

    fun normalize(
        current: Set<Int>,
        singleAudioOnly: Boolean,
        available: Set<Int>,
    ): Set<Int> {
        val filtered = current.filter { available.contains(it) }.toSet()
        if (singleAudioOnly && filtered.size > 1) {
            return setOf(filtered.min())
        }
        return filtered
    }

    fun effectiveVolume(index: Int, audible: Set<Int>, slotVolume: Float): Float =
        if (audible.contains(index)) slotVolume.coerceIn(0f, 1f) else 0f
}
