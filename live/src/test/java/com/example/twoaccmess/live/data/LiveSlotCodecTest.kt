package com.example.twoaccmess.live.data

import com.example.twoaccmess.live.source.SourceType
import com.example.twoaccmess.live.source.StreamSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveSlotCodecTest {

    @Test
    fun roundTripPreservesEveryField() {
        val slots = listOf(
            LiveSlot(0, StreamSource(SourceType.TIKTOK_WEB, "https://www.tiktok.com/@a/live", "@a · LIVE")),
            LiveSlot(1, StreamSource(SourceType.HLS, "https://cdn.example.com/live/index.m3u8?token=1", "Sân khấu\tchính")),
            LiveSlot(2, null),
            LiveSlot(3, StreamSource(SourceType.DASH, "https://cdn.example.com/live/manifest.mpd", "DASH")),
        )

        val encoded = LiveSlotCodec.encode(slots)
        val decoded = LiveSlotCodec.decode(encoded)

        assertEquals(4, decoded.size)
        assertEquals(slots, decoded)
    }

    @Test
    fun emptyListEncodesToEmptyStringAndDecodesToEmptyGrid() {
        val encoded = LiveSlotCodec.encode(LiveSlot.emptyGrid())
        assertEquals("", encoded)
        assertEquals(LiveSlot.emptyGrid(), LiveSlotCodec.decode(encoded))
        assertEquals(LiveSlot.emptyGrid(), LiveSlotCodec.decode(null))
    }

    @Test
    fun corruptedRowsAreSkippedWithoutLosingValidOnes() {
        val encoded = buildString {
            append("9\tHLS\tbad\tindex\tignored\n")
            append("0\tNOT_A_TYPE\tx\thttps://cdn.example.com/a.m3u8\n")
            append("1\tHLS\tGood\thttps%3A%2F%2Fcdn.example.com%2Flive.m3u8\n")
            append("2\tHLS\tEmpty url\t\n")
        }

        val decoded = LiveSlotCodec.decode(encoded)
        assertEquals(4, decoded.size)
        assertEquals("Good", decoded[1].source?.label)
        assertNull(decoded[0].source)
        assertNull(decoded[2].source)
        assertEquals(1, decoded.count { it.source != null })
    }

    @Test
    fun duplicateIndexesAreNormalizedToOneEntry() {
        val encoded = LiveSlotCodec.encode(
            listOf(
                LiveSlot(0, StreamSource(SourceType.HLS, "https://a.example.com/a.m3u8", "A")),
                LiveSlot(0, StreamSource(SourceType.HLS, "https://b.example.com/b.m3u8", "B")),
            ),
        )
        val decoded = LiveSlotCodec.decode(encoded)
        assertEquals("A", decoded[0].source?.label)
        assertTrue(decoded.drop(1).all { it.source == null })
    }
}
