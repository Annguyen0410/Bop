package com.example.twoaccmess.live.source

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Quy tắc văn bản theo nền tảng: nhãn, nhận diện trang LIVE/link chia sẻ/trang đăng nhập.
 * Từ Bop 2.5.0 lưới trộn được TikTok/YouTube/Facebook/trang web bất kỳ.
 */
class PlatformAdapterTest {

    @Test
    fun tikTokBehaviorIsUnchanged() {
        val adapter = PlatformAdapter.of(SourceType.TIKTOK_WEB)
        assertTrue(adapter.isLivePageUrl("https://www.tiktok.com/@creator/live"))
        assertFalse(adapter.isLivePageUrl("https://www.tiktok.com/@creator"))
        assertFalse(adapter.isLivePageUrl(null))
        assertEquals("@creator", adapter.liveHandle("https://www.tiktok.com/@creator/live"))
        assertTrue(adapter.isShareLink("https://vm.tiktok.com/ZMabc123/"))
        assertTrue(adapter.isLoginUrl("https://www.tiktok.com/login?redirect_url=x"))
        assertTrue(adapter.isPlatformUrl("https://www.tiktok.com/@creator/live"))
        assertFalse(adapter.isPlatformUrl("https://accounts.google.com/ServiceLogin"))
    }

    @Test
    fun youtubeRecognizesLivePagesShareLinksAndGoogleAuth() {
        val adapter = PlatformAdapter.of(SourceType.YOUTUBE_WEB)
        assertEquals("@kenh", adapter.liveHandle("https://www.youtube.com/@kenh/live"))
        assertTrue(adapter.isLivePageUrl("https://www.youtube.com/@kenh/live"))
        assertTrue(adapter.isShareLink("https://youtu.be/abc123"))
        assertTrue(adapter.isShareLink("https://www.youtube.com/shorts/abc123"))
        // Đăng nhập Google là luồng đăng nhập của YouTube, không phải "trang ngoài".
        assertTrue(adapter.isLoginUrl("https://accounts.google.com/ServiceLogin?continue=x"))
        assertFalse(adapter.isPlatformUrl("https://accounts.google.com/ServiceLogin"))
        assertTrue(adapter.isPlatformUrl("https://www.youtube.com/watch?v=abc"))
        assertEquals(PlatformAdapter.YOUTUBE_LOGIN_URL, adapter.loginUrl)
    }

    @Test
    fun facebookRecognizesVideoPathsShareLinksAndCheckpoints() {
        val adapter = PlatformAdapter.of(SourceType.FACEBOOK_WEB)
        assertTrue(adapter.isLivePageUrl("https://www.facebook.com/trang/videos/12345"))
        assertTrue(adapter.isShareLink("https://fb.watch/abc123/"))
        assertTrue(adapter.isShareLink("https://www.facebook.com/share/v/abc/"))
        assertTrue(adapter.isLoginUrl("https://www.facebook.com/login/device-based/regular/login/"))
        assertTrue(adapter.isLoginUrl("https://www.facebook.com/checkpoint/?next=x"))
        assertFalse(adapter.isPlatformUrl("https://example.com/live"))
        assertEquals(PlatformAdapter.FACEBOOK_LOGIN_URL, adapter.loginUrl)
    }

    @Test
    fun genericWebTreatsEveryHostAsItsOwnPlatform() {
        val adapter = PlatformAdapter.of(SourceType.WEB)
        assertTrue(adapter.isPlatformUrl("https://kick.com/somechannel"))
        assertTrue(adapter.isLivePageUrl("https://kick.com/somechannel"))
        assertFalse(adapter.isLoginUrl("https://kick.com/somechannel"))
        assertTrue(adapter.isLoginUrl("https://kick.com/login"))
        assertEquals("kick.com · LIVE", adapter.defaultLabel("https://kick.com/somechannel"))
        // Trang web bất kỳ không có trang đăng nhập chung: không được rơi về trang login TikTok.
        assertEquals("", adapter.loginUrl)
        assertFalse(adapter.isShareLink("https://kick.com/somechannel"))
    }

    @Test
    fun detectMapsHostsAndManifestsToTypes() {
        assertEquals(SourceType.TIKTOK_WEB, PlatformAdapter.detect("https://www.tiktok.com/@a/live").type)
        assertEquals(SourceType.YOUTUBE_WEB, PlatformAdapter.detect("https://youtu.be/x").type)
        assertEquals(SourceType.FACEBOOK_WEB, PlatformAdapter.detect("https://fb.watch/x").type)
        assertEquals(SourceType.HLS, PlatformAdapter.detect("https://cdn.example.com/live.m3u8").type)
        assertEquals(SourceType.DASH, PlatformAdapter.detect("https://cdn.example.com/live.mpd").type)
        assertEquals(SourceType.WEB, PlatformAdapter.detect("https://kick.com/kênh").type)
    }
}