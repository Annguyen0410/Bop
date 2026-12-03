package com.example.twoaccmess.live.diagnostics

import com.example.twoaccmess.live.data.QualityPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ResourceGovernorTest {

    private val governor = ResourceGovernor()

    @Test
    fun healthyDeviceAllowsFourLargeStreams() {
        val decision = governor.evaluate(
            ResourceSignals(
                thermalStatus = 0,
                availableRamMb = 6_000,
                totalRamMb = 12_288,
                maxAvcInstances = 8,
            ),
        )
        assertEquals(LoadLevel.NORMAL, decision.level)
        assertEquals(4, decision.maxConcurrentNativePlayers)
        assertNull(decision.qualityCap)
        assertTrue(!decision.isDegraded)
    }

    @Test
    fun severeThermalThrottlesToTwoStreamsAt360p() {
        val decision = governor.evaluate(
            ResourceSignals(thermalStatus = 3, availableRamMb = 6_000, totalRamMb = 12_288, maxAvcInstances = 8),
        )
        assertEquals(LoadLevel.REDUCED, decision.level)
        assertEquals(2, decision.maxConcurrentNativePlayers)
        assertEquals(QualityPreset.P360, decision.qualityCap)
    }

    @Test
    fun criticalThermalKeepsSingleStream() {
        val decision = governor.evaluate(
            ResourceSignals(thermalStatus = 4, availableRamMb = 6_000, totalRamMb = 12_288, maxAvcInstances = 8),
        )
        assertEquals(LoadLevel.CRITICAL, decision.level)
        assertEquals(1, decision.maxConcurrentNativePlayers)
        assertEquals(QualityPreset.P360, decision.qualityCap)
    }

    @Test
    fun lowMemoryThrottlesEvenWhenCool() {
        val decision = governor.evaluate(
            ResourceSignals(thermalStatus = 0, availableRamMb = 1_000, totalRamMb = 12_288, maxAvcInstances = 8),
        )
        assertEquals(LoadLevel.REDUCED, decision.level)
        assertEquals(2, decision.maxConcurrentNativePlayers)
    }

    @Test
    fun criticallyLowMemoryDropsToOneStream() {
        val decision = governor.evaluate(
            ResourceSignals(thermalStatus = 0, availableRamMb = 400, totalRamMb = 12_288, maxAvcInstances = 8),
        )
        assertEquals(LoadLevel.CRITICAL, decision.level)
        assertEquals(1, decision.maxConcurrentNativePlayers)
    }

    @Test
    fun twoAvcDecodersLimitsConcurrency() {
        val decision = governor.evaluate(
            ResourceSignals(thermalStatus = 0, availableRamMb = 6_000, totalRamMb = 12_288, maxAvcInstances = 2),
        )
        assertEquals(LoadLevel.REDUCED, decision.level)
        assertEquals(2, decision.maxConcurrentNativePlayers)
    }

    @Test
    fun unknownDecoderCountFallsBackToOneStream() {
        val decision = governor.evaluate(
            ResourceSignals(thermalStatus = 0, availableRamMb = 6_000, totalRamMb = 12_288, maxAvcInstances = 0),
        )
        assertEquals(1, decision.maxConcurrentNativePlayers)
    }
}
