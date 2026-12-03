package com.example.twoaccmess.live.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackPolicyTest {

    private val audio = AudioController()
    private val reconnect = ReconnectPolicy(baseDelayMs = 1_000L, maxDelayMs = 15_000L)

    @Test
    fun singleAudioModeKeepsOnlyOneSourceAudible() {
        val first = audio.toggle(current = emptySet(), index = 2, singleAudioOnly = true)
        assertEquals(setOf(2), first)

        val second = audio.toggle(current = first, index = 0, singleAudioOnly = true)
        assertEquals(setOf(0), second)

        val muted = audio.toggle(current = second, index = 0, singleAudioOnly = true)
        assertEquals(emptySet<Int>(), muted)
    }

    @Test
    fun multiAudioModeAllowsSeveralAudibleSources() {
        var audible = audio.toggle(emptySet(), 1, singleAudioOnly = false)
        audible = audio.toggle(audible, 3, singleAudioOnly = false)
        assertEquals(setOf(1, 3), audible)
    }

    @Test
    fun normalizeDropsUnavailableSlotsAndCollapsesToLowestWhenSingle() {
        val normalized = audio.normalize(setOf(1, 3, 5), singleAudioOnly = true, available = setOf(1, 3))
        assertEquals(setOf(1), normalized)
        assertEquals(emptySet<Int>(), audio.normalize(setOf(2), singleAudioOnly = false, available = setOf(1, 3)))
    }

    @Test
    fun effectiveVolumeMutesUnaudibleSlots() {
        assertEquals(0f, audio.effectiveVolume(1, setOf(2), 0.8f), 0.0001f)
        assertEquals(0.8f, audio.effectiveVolume(2, setOf(2), 0.8f), 0.0001f)
    }

    @Test
    fun reconnectBackoffGrowsAndIsCapped() {
        assertEquals(0L, reconnect.delayFor(0))
        assertEquals(1_000L, reconnect.delayFor(1))
        assertEquals(2_000L, reconnect.delayFor(2))
        assertEquals(4_000L, reconnect.delayFor(3))
        assertEquals(15_000L, reconnect.delayFor(20))
    }

    @Test
    fun reconnectRespectsSettingsAndAttemptLimit() {
        assertTrue(reconnect.shouldRetry(attempt = 1, maxAttempts = 3, autoReconnect = true))
        assertTrue(reconnect.shouldRetry(attempt = 3, maxAttempts = 3, autoReconnect = true))
        assertFalse(reconnect.shouldRetry(attempt = 4, maxAttempts = 3, autoReconnect = true))
        assertFalse(reconnect.shouldRetry(attempt = 1, maxAttempts = 3, autoReconnect = false))
    }
}
