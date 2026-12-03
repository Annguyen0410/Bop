package com.example.twoaccmess.live.data

import com.example.twoaccmess.live.source.StreamSource

/**
 * Một ô trong lưới 2 × 2. [index] luôn nằm trong 0..3.
 */
data class LiveSlot(
    val index: Int,
    val source: StreamSource? = null,
) {
    val isOccupied: Boolean
        get() = source != null

    companion object {
        const val COUNT: Int = 4

        fun emptyGrid(): List<LiveSlot> = List(COUNT) { LiveSlot(it) }

        /** Chuẩn hóa danh sách bất kỳ thành đúng 4 ô theo thứ tự, bỏ index trùng hoặc ngoài phạm vi. */
        fun normalize(slots: List<LiveSlot>): List<LiveSlot> = List(COUNT) { index ->
            slots.firstOrNull { it.index == index && it.source != null } ?: LiveSlot(index)
        }
    }
}
