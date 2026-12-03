package com.example.twoaccmess.live.playback

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.twoaccmess.live.data.AppSettings
import com.example.twoaccmess.live.source.SourceType
import com.example.twoaccmess.live.source.StreamSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Kiểm thử trên thiết bị: tạo/giải phóng 4 ExoPlayer độc lập.
 * Không cần mạng vì test chỉ kiểm tra vòng đời player, không chờ phát nội dung.
 */
@RunWith(AndroidJUnit4::class)
class QuadPlayerManagerTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun nativeSource(index: Int) = StreamSource(
        type = SourceType.HLS,
        url = "https://example.invalid/live/$index.m3u8",
        label = "Test $index",
    )

    @Test
    fun createsFourIndependentPlayersAndReleasesThem() {
        instrumentation.runOnMainSync {
            val manager = QuadPlayerManager(context)
            val settings = AppSettings()

            for (index in 0..3) {
                manager.attach(index, nativeSource(index), settings)
            }

            assertEquals(4, manager.activePlayerCount)
            assertEquals(4, manager.states.value.size)
            assertNotSame(manager.playerAt(0), manager.playerAt(1))

            manager.detach(1)
            assertEquals(3, manager.activePlayerCount)
            assertNull(manager.playerAt(1))

            manager.release()
            assertEquals(0, manager.activePlayerCount)
            assertTrue(manager.states.value.isEmpty())
        }
    }

    @Test
    fun audioSelectionOnlyUnmutesChosenSlot() {
        instrumentation.runOnMainSync {
            val manager = QuadPlayerManager(context)
            val settings = AppSettings()
            for (index in 0..3) {
                manager.attach(index, nativeSource(index), settings)
            }

            manager.setAudibleSlots(setOf(2))
            assertEquals(1f, manager.playerAt(2)?.volume ?: 0f, 0.001f)
            assertEquals(0f, manager.playerAt(0)?.volume ?: 1f, 0.001f)
            assertEquals(0f, manager.playerAt(3)?.volume ?: 1f, 0.001f)

            manager.release()
        }
    }

    @Test
    fun stopAllPausesPlayersButKeepsThemAttached() {
        instrumentation.runOnMainSync {
            val manager = QuadPlayerManager(context)
            for (index in 0..3) {
                manager.attach(index, nativeSource(index), AppSettings())
            }

            manager.stopAll()
            assertEquals(4, manager.activePlayerCount)
            assertTrue(manager.states.value.values.all { it.status == NativePlaybackStatus.STOPPED })

            manager.release()
        }
    }
}
