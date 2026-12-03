package com.example.twoaccmess.live.source

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamValidatorTest {

    private val validator = StreamValidator()

    private fun assertValid(type: SourceType, url: String) {
        val result = validator.validate(type, url)
        assertTrue("Expected valid for $url but was $result", result is UrlValidation.Valid)
    }

    private fun assertInvalid(type: SourceType, url: String) {
        val result = validator.validate(type, url)
        assertTrue("Expected invalid for $url but was $result", result is UrlValidation.Invalid)
    }

    @Test
    fun acceptsOfficialTikTokLivePaths() {
        assertValid(SourceType.TIKTOK_WEB, "https://www.tiktok.com/@creator/live")
        assertValid(SourceType.TIKTOK_WEB, "https://www.tiktok.com/@creator/live/")
        assertValid(SourceType.TIKTOK_WEB, "https://www.tiktok.com/@creator_1/live?lang=vi")
        assertValid(SourceType.TIKTOK_WEB, "https://m.tiktok.com/@creator/live")
        assertValid(
            SourceType.TIKTOK_WEB,
            "https://www.tiktok.com/@creator/live?is_from_webapp=1&sender_device=pc",
        )
    }

    @Test
    fun acceptsShareLinksAndExtractsUrlFromShareText() {
        assertValid(SourceType.TIKTOK_WEB, "https://vm.tiktok.com/ZMabc123/")
        assertValid(SourceType.TIKTOK_WEB, "https://vt.tiktok.com/ZSabc123/")
        assertValid(SourceType.TIKTOK_WEB, "https://www.tiktok.com/t/ZTabc123/")

        val pasted = validator.validate(
            SourceType.TIKTOK_WEB,
            "Xem live của Creator: https://www.tiktok.com/@creator/live?lang=vi (đang live)",
        )
        assertEquals(
            UrlValidation.Valid("https://www.tiktok.com/@creator/live?lang=vi"),
            pasted,
        )
    }

    @Test
    fun rejectsNonLiveOrForeignTikTokLinks() {
        assertInvalid(SourceType.TIKTOK_WEB, "")
        assertInvalid(SourceType.TIKTOK_WEB, "https://www.tiktok.com/@creator")
        assertInvalid(SourceType.TIKTOK_WEB, "https://www.tiktok.com/@creator/video/123")
        assertInvalid(SourceType.TIKTOK_WEB, "https://www.example.com/@creator/live")
        assertInvalid(SourceType.TIKTOK_WEB, "http://www.tiktok.com/@creator/live")
    }

    @Test
    fun acceptsHlsAndDashManifests() {
        assertValid(SourceType.HLS, "https://cdn.example.com/live/index.m3u8")
        assertValid(SourceType.HLS, "https://cdn.example.com/live/index.M3U8?token=abc")
        assertValid(SourceType.DASH, "https://cdn.example.com/live/manifest.mpd")
        assertValid(SourceType.HLS, "http://localhost:8080/live.m3u8")
        assertValid(SourceType.HLS, "http://127.0.0.1:8080/live.m3u8")
    }

    @Test
    fun rejectsWrongFormatOrUnsafeUrls() {
        assertInvalid(SourceType.HLS, "https://cdn.example.com/video.mp4")
        assertInvalid(SourceType.DASH, "https://cdn.example.com/live/index.m3u8")
        assertInvalid(SourceType.HLS, "ftp://cdn.example.com/live/index.m3u8")
        assertInvalid(SourceType.HLS, "https://user:pass@cdn.example.com/live.m3u8")
        assertInvalid(SourceType.HLS, "https://cdn.example.com/live my stream.m3u8")
        assertInvalid(SourceType.HLS, "not a url")
    }

    @Test
    fun normalizesOnlyTrimmingWhitespace() {
        val result = validator.validate(SourceType.HLS, "  https://cdn.example.com/live/index.m3u8  ")
        assertEquals(
            UrlValidation.Valid("https://cdn.example.com/live/index.m3u8"),
            result,
        )
    }

    @Test
    fun acceptsYouTubeLiveAndVideoLinks() {
        assertValid(SourceType.YOUTUBE_WEB, "https://www.youtube.com/@kenh/live")
        assertValid(SourceType.YOUTUBE_WEB, "https://www.youtube.com/watch?v=abc123")
        assertValid(SourceType.YOUTUBE_WEB, "https://youtu.be/abc123")
        assertValid(SourceType.YOUTUBE_WEB, "https://m.youtube.com/@kenh/live?feature=share")
        assertInvalid(SourceType.YOUTUBE_WEB, "https://www.youtube.com/@kenh")
        assertInvalid(SourceType.YOUTUBE_WEB, "https://www.tiktok.com/@a/live")
    }

    @Test
    fun acceptsFacebookVideoAndShareLinks() {
        assertValid(SourceType.FACEBOOK_WEB, "https://www.facebook.com/trang/videos/12345/")
        assertValid(SourceType.FACEBOOK_WEB, "https://www.facebook.com/watch/?v=12345")
        assertValid(SourceType.FACEBOOK_WEB, "https://fb.watch/abc123/")
        assertValid(SourceType.FACEBOOK_WEB, "https://www.facebook.com/share/v/abc/")
        assertInvalid(SourceType.FACEBOOK_WEB, "https://www.facebook.com/trang.giai.tri")
        assertInvalid(SourceType.FACEBOOK_WEB, "https://example.com/videos/123")
    }

    @Test
    fun genericWebAcceptsAnyHttpsPage() {
        assertValid(SourceType.WEB, "https://kick.com/kenh")
        assertValid(SourceType.WEB, "https://www.instagram.com/kenh/live")
        assertInvalid(SourceType.WEB, "ftp://kick.com/kenh")
        assertInvalid(SourceType.WEB, "https://user:pass@kick.com/kenh")
    }

    @Test
    fun detectChoosesPlatformFromPastedUrl() {
        assertEquals(SourceType.TIKTOK_WEB, validator.detect("dán link: https://vm.tiktok.com/x/ nhé"))
        assertEquals(SourceType.YOUTUBE_WEB, validator.detect("https://www.youtube.com/@a/live"))
        assertEquals(SourceType.FACEBOOK_WEB, validator.detect("https://fb.watch/x"))
        assertEquals(SourceType.HLS, validator.detect("https://cdn.example.com/a.m3u8"))
        assertEquals(SourceType.DASH, validator.detect("https://cdn.example.com/a.mpd"))
        assertEquals(SourceType.WEB, validator.detect("https://kick.com/a"))
    }
}
