package com.example.twoaccmess.live.source

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamRepositoryTest {

    private val repository = StreamRepository()

    @Test
    fun buildsTikTokSourceWithHandleLabel() {
        val result = repository.build(
            type = SourceType.TIKTOK_WEB,
            rawUrl = "https://www.tiktok.com/@ca_si_a/live",
        )
        assertTrue(result is SourceBuildResult.Ready)
        val source = (result as SourceBuildResult.Ready).source
        assertEquals(SourceType.TIKTOK_WEB, source.type)
        assertEquals("@ca_si_a · LIVE", source.label)
    }

    @Test
    fun buildsHlsSourceAndKeepsCustomLabel() {
        val result = repository.build(
            type = SourceType.HLS,
            rawUrl = "https://cdn.example.com/hls/live-720/index.m3u8",
            label = "Sân khấu chính",
        )
        val source = (result as SourceBuildResult.Ready).source
        assertEquals("Sân khấu chính", source.label)
        assertEquals(SourceType.HLS, source.type)
    }

    @Test
    fun hlsLabelFallsBackToHostAndName() {
        val result = repository.build(
            type = SourceType.HLS,
            rawUrl = "https://cdn.example.com/hls/live-720/index.m3u8",
        )
        val source = (result as SourceBuildResult.Ready).source
        assertEquals("cdn.example.com · index (HLS)", source.label)
    }

    @Test
    fun rejectsInvalidUrlWithMessage() {
        val result = repository.build(SourceType.HLS, "https://cdn.example.com/video.mp4")
        assertTrue(result is SourceBuildResult.Rejected)
        assertTrue((result as SourceBuildResult.Rejected).message.contains(".m3u8"))
    }

    @Test
    fun shareLinkGetsShareLabel() {
        val result = repository.build(SourceType.TIKTOK_WEB, "https://vm.tiktok.com/ZMabc123/")
        val source = (result as SourceBuildResult.Ready).source
        assertEquals("TikTok LIVE · link chia sẻ", source.label)
    }

    @Test
    fun adapterDetectsLoginAndShareUrls() {
        val adapter = PlatformAdapter.of(SourceType.TIKTOK_WEB)
        assertTrue(
            adapter.isLoginUrl(
                "https://www.tiktok.com/login?redirect_url=https%3A%2F%2Fwww.tiktok.com%2F%40a%2Flive",
            ),
        )
        assertTrue(adapter.isLoginUrl("https://www.tiktok.com/signup"))
        assertTrue(adapter.isLoginUrl("https://www.tiktok.com/auth/callback/"))
        assertTrue(!adapter.isLoginUrl("https://www.tiktok.com/@creator/live"))
        assertTrue(adapter.isShareLink("https://vm.tiktok.com/ZMabc123/"))
        assertTrue(adapter.isShareLink("https://www.tiktok.com/t/ZTabc123/"))
        assertTrue(!adapter.isShareLink("https://www.tiktok.com/@creator/live"))
        assertTrue(adapter.isPlatformUrl("https://www.tiktok.com/foryou"))
        assertTrue(!adapter.isPlatformUrl("https://accounts.google.com/o/oauth2"))
        assertTrue(!adapter.isPlatformUrl(null))
    }

    @Test
    fun tikTokAdapterDetectsLivePaths() {
        val adapter = PlatformAdapter.of(SourceType.TIKTOK_WEB)
        assertTrue(adapter.isLivePageUrl("https://www.tiktok.com/@creator/live"))
        assertTrue(!adapter.isLivePageUrl("https://www.tiktok.com/@creator"))
        assertTrue(!adapter.isLivePageUrl(null))
        assertEquals("@creator", adapter.liveHandle("https://www.tiktok.com/@creator/live"))
    }
}
