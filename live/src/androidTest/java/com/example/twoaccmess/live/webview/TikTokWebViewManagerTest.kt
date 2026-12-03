package com.example.twoaccmess.live.webview

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Kiểm thử trên thiết bị: mỗi ô có WebView riêng và được tái sử dụng qua recomposition.
 * Test này không tải TikTok (không cần mạng, không đăng nhập).
 */
@RunWith(AndroidJUnit4::class)
class PlatformWebViewManagerTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun createsAndReusesOneWebViewPerSlot() {
        instrumentation.runOnMainSync {
            val manager = PlatformWebViewManager(context)
            val views = (0 until 4).map { index -> manager.obtain(index) }

            assertEquals(4, views.toSet().size)
            assertSame(views[0], manager.obtain(0))
            assertTrue(views.all { it.settings.javaScriptEnabled })
            assertTrue(views.all { it.settings.domStorageEnabled })
            assertTrue(views.all { it.settings.supportZoom() })
            assertTrue(views.all { it.settings.builtInZoomControls })
            assertTrue(views.all { !it.settings.displayZoomControls })

            manager.destroyAll()
            val recreated = manager.obtain(0)
            assertNotSame(views[0], recreated)
            manager.destroyAll()
        }
    }

    @Test
    fun mutesOnlyTheSelectedWebView() {
        instrumentation.runOnMainSync {
            val manager = PlatformWebViewManager(context)
            // Kiểm tra mute độc lập khi tắt chế độ một nguồn âm thanh; mặc định
            // manager tự mute các ô còn lại để giữ đúng một nguồn tiếng.
            manager.setSingleAudioOnly(false)
            val first = manager.obtain(0)
            manager.obtain(1)

            manager.toggleMute(0)
            assertTrue(manager.stateOf(0).muted)
            assertFalse(manager.stateOf(1).muted)
            if (WebViewFeature.isFeatureSupported(WebViewFeature.MUTE_AUDIO)) {
                assertTrue(WebViewCompat.isAudioMuted(first))
            }

            manager.toggleMute(0)
            assertFalse(manager.stateOf(0).muted)
            if (WebViewFeature.isFeatureSupported(WebViewFeature.MUTE_AUDIO)) {
                assertFalse(WebViewCompat.isAudioMuted(first))
            }

            manager.destroyAll()
        }
    }

    @Test
    fun switchesOnlySelectedSlotToMobileCommentLayout() {
        instrumentation.runOnMainSync {
            val manager = PlatformWebViewManager(context)
            val first = manager.obtain(0)
            val second = manager.obtain(1)
            val desktopUserAgent = first.settings.userAgentString

            assertTrue(manager.stateOf(0).desktopLayout)
            assertTrue(manager.stateOf(1).desktopLayout)
            assertTrue(desktopUserAgent.contains("Windows NT"))

            manager.setSlotDesktopLayout(0, false)

            assertFalse(manager.stateOf(0).desktopLayout)
            assertTrue(manager.stateOf(1).desktopLayout)
            assertFalse(first.settings.userAgentString.contains("Windows NT"))
            assertTrue(second.settings.userAgentString.contains("Windows NT"))

            manager.setSlotDesktopLayout(0, true)
            assertTrue(manager.stateOf(0).desktopLayout)
            assertEquals(desktopUserAgent, first.settings.userAgentString)
            manager.destroyAll()
        }
    }

    @Test
    fun initialStatusIsIdleForEverySlot() {
        instrumentation.runOnMainSync {
            val manager = PlatformWebViewManager(context)
            assertEquals(WebPageStatus.IDLE, manager.stateOf(0).status)
            manager.obtain(0)
            val state = manager.stateOf(0)
            assertEquals(WebPageStatus.IDLE, state.status)
            assertFalse(state.muted)
            manager.destroy(0)
        }
    }
}
