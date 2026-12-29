package com.example.twoaccmess.live.source

import java.net.URI
import java.util.Locale

/**
 * Xử lý thuần văn bản theo từng nền tảng: nhãn mặc định, nhận diện trang LIVE, link chia
 * sẻ và trang đăng nhập. Từ Bop 2.5.0 lưới hỗ trợ TikTok, YouTube, Facebook và trang web
 * bất kỳ; mỗi nền tảng có một adapter cùng một giao diện.
 *
 * Adapter chỉ đọc URL — nó không đọc, giải mã hay can thiệp vào luồng video của bất kỳ nền
 * tảng nào. Trang đăng nhập chỉ được mở để người dùng tự đăng nhập thủ công trong WebView
 * dùng chung (đăng nhập một lần cho tất cả ô cùng nền tảng).
 */
class PlatformAdapter(val type: SourceType) {

    /** Nhãn mặc định cho một URL của nền tảng này. */
    fun defaultLabel(url: String): String = when (type) {
        SourceType.TIKTOK_WEB -> {
            val handle = liveHandle(url)
            when {
                handle != null -> "$handle · LIVE"
                isShareLink(url) -> "TikTok LIVE · link chia sẻ"
                else -> "TikTok LIVE"
            }
        }
        SourceType.YOUTUBE_WEB -> {
            val handle = liveHandle(url)
            when {
                handle != null -> "$handle · LIVE"
                isShareLink(url) -> "YouTube · link chia sẻ"
                else -> "YouTube LIVE"
            }
        }
        SourceType.FACEBOOK_WEB -> when {
            isShareLink(url) -> "Facebook · link chia sẻ"
            url.contains("/live", ignoreCase = true) -> "Facebook LIVE"
            else -> "Facebook video"
        }
        SourceType.WEB -> {
            val host = runCatching { URI(url).host }.getOrNull()?.lowercase(Locale.US).orEmpty()
            if (host.isEmpty()) "Trang web" else "$host · LIVE"
        }
        SourceType.HLS -> "HLS"
        SourceType.DASH -> "DASH"
    }

    /** Trả về `@user`/`@kênh` nếu URL là trang LIVE của nền tảng, ngược lại null. */
    fun liveHandle(url: String): String? {
        val uri = runCatching { URI(url) }.getOrNull() ?: return null
        val segments = uri.path.orEmpty().split('/').filter { it.isNotBlank() }
        return when (type) {
            SourceType.TIKTOK_WEB -> {
                if (segments.size < 2) return null
                if (!segments[0].startsWith("@") || segments[0].length <= 1) return null
                if (!segments[1].equals("live", ignoreCase = true)) return null
                segments[0]
            }
            SourceType.YOUTUBE_WEB -> {
                // Trang LIVE kênh: /@ten/live (yêu cầu /live để không lẫn video thường).
                if (segments.size < 2) return null
                if (!segments[0].startsWith("@") || segments[0].length <= 1) return null
                if (!segments[1].equals("live", ignoreCase = true)) return null
                segments[0]
            }
            else -> null
        }
    }

    /** True khi URL hiện tại là trang LIVE (không xác nhận được video đang phát). */
    fun isLivePageUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val parsed = runCatching { URI(url) }.getOrNull() ?: return false
        if (!isPlatformUrl(parsed)) return false
        return when (type) {
            SourceType.TIKTOK_WEB, SourceType.YOUTUBE_WEB -> liveHandle(url) != null
            SourceType.FACEBOOK_WEB -> isLivePath(parsed)
            SourceType.WEB -> true
            else -> false
        }
    }

    /** True khi URL thuộc tên miền của nền tảng (phân biệt trang login bên thứ ba). */
    fun isPlatformUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val parsed = runCatching { URI(url) }.getOrNull() ?: return false
        return isPlatformUrl(parsed)
    }

    /** True với link rút gọn/chia sẻ của nền tảng (`vm.tiktok.com`, `youtu.be`, `fb.watch`…). */
    fun isShareLink(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val parsed = runCatching { URI(url) }.getOrNull() ?: return false
        if (!isPlatformUrl(parsed)) return false
        val host = parsed.host?.lowercase(Locale.US).orEmpty()
        val segments = parsed.path.orEmpty().split('/').filter { it.isNotBlank() }
        return when (type) {
            SourceType.TIKTOK_WEB -> {
                if (host == "vm.tiktok.com" || host == "vt.tiktok.com") return true
                segments.size >= 2 && segments[0].equals("t", ignoreCase = true)
            }
            SourceType.YOUTUBE_WEB -> host == "youtu.be" ||
                (segments.isNotEmpty() && segments[0].equals("shorts", ignoreCase = true))
            SourceType.FACEBOOK_WEB -> host == "fb.watch" || host == "fb.me" ||
                (segments.isNotEmpty() && segments[0].equals("share", ignoreCase = true))
            else -> false
        }
    }

    /**
     * True khi trang hiện tại là trang đăng nhập/đăng ký/xác minh của nền tảng (hoặc của
     * nhà cung cấp đăng nhập bên thứ ba như Google/Facebook Login). Ứng dụng chỉ mở trang
     * này để người dùng đăng nhập thủ công, không tự động hoá.
     */
    fun isLoginUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val parsed = runCatching { URI(url) }.getOrNull() ?: return false
        val host = parsed.host?.lowercase(Locale.US).orEmpty()
        val path = parsed.path.orEmpty().lowercase(Locale.US)
        // Nhà cung cấp đăng nhập bên thứ ba — đúng cho mọi nền tảng web.
        if (host == "accounts.google.com" || host.endsWith(".google.com") && host.contains("accounts")) {
            return true
        }
        if ((host == "facebook.com" || host.endsWith(".facebook.com")) &&
            (path.contains("/login") || path.contains("/checkpoint") || path.contains("/recover"))
        ) {
            return true
        }
        if (!isPlatformUrl(parsed)) return false
        val authCallback = path.contains("/auth/") ||
            path.endsWith("/auth") ||
            path.contains("/oauth/") ||
            path.endsWith("/oauth")
        return path.contains("/login") ||
            path.contains("/signin") ||
            path.contains("/signup") ||
            path.startsWith("/passport") ||
            authCallback ||
            path.contains("captcha") ||
            path.contains("/verify") ||
            path.contains("/checkpoint")
    }

    /**
     * Trang đăng nhập chính thức của nền tảng, mở trong chính WebView của ô.
     * Trang web bất kỳ không có trang đăng nhập chung: chuỗi rỗng để manager dùng
     * chính URL của ô (người dùng tự đăng nhập trên trang đó).
     */
    val loginUrl: String
        get() = when (type) {
            SourceType.TIKTOK_WEB -> TIKTOK_LOGIN_URL
            SourceType.YOUTUBE_WEB -> YOUTUBE_LOGIN_URL
            SourceType.FACEBOOK_WEB -> FACEBOOK_LOGIN_URL
            SourceType.WEB, SourceType.HLS, SourceType.DASH -> ""
        }

    private fun isLivePath(uri: URI): Boolean {
        val path = uri.path.orEmpty().lowercase(Locale.US)
        return path.contains("/live") || path.contains("/videos/") || path.contains("/watch")
    }

    private fun isPlatformUrl(uri: URI): Boolean {
        val host = uri.host?.lowercase(Locale.US).orEmpty()
        return when (type) {
            SourceType.TIKTOK_WEB -> host == "tiktok.com" || host.endsWith(".tiktok.com")
            SourceType.YOUTUBE_WEB -> host == "youtube.com" || host.endsWith(".youtube.com") ||
                host == "youtu.be" || host == "googlevideo.com" || host.endsWith(".googlevideo.com")
            SourceType.FACEBOOK_WEB -> host == "facebook.com" || host.endsWith(".facebook.com") ||
                host == "fb.watch" || host == "fb.me" ||
                host == "fbcdn.net" || host.endsWith(".fbcdn.net")
            // Trang web bất kỳ: không có tên miền "riêng" để so sánh, coi mọi URL là của trang.
            SourceType.WEB -> true
            SourceType.HLS, SourceType.DASH -> true
        }
    }

    companion object {
        const val TIKTOK_LOGIN_URL = "https://www.tiktok.com/login"
        const val YOUTUBE_LOGIN_URL = "https://accounts.google.com/ServiceLogin"
        const val FACEBOOK_LOGIN_URL = "https://www.facebook.com/login"

        /** Adapter cho một loại nguồn đã chọn trong hộp thoại Thêm LIVE. */
        fun of(type: SourceType): PlatformAdapter = PlatformAdapter(type)

        /**
         * Adapter suy ra từ URL: dùng cho các callback của WebView khi chỉ có URL trong tay
         * (nhận diện trang login, trang đã rời nền tảng, nhãn).
         */
        fun detect(url: String?): PlatformAdapter {
            val host = runCatching { URI(url.orEmpty()).host }.getOrNull()?.lowercase(Locale.US).orEmpty()
            val path = runCatching { URI(url.orEmpty()).path }.getOrNull()?.lowercase(Locale.US).orEmpty()
            return when {
                host == "tiktok.com" || host.endsWith(".tiktok.com") -> PlatformAdapter(SourceType.TIKTOK_WEB)
                host == "youtube.com" || host.endsWith(".youtube.com") || host == "youtu.be" ->
                    PlatformAdapter(SourceType.YOUTUBE_WEB)
                host == "facebook.com" || host.endsWith(".facebook.com") || host == "fb.watch" || host == "fb.me" ->
                    PlatformAdapter(SourceType.FACEBOOK_WEB)
                path.endsWith(".m3u8") -> PlatformAdapter(SourceType.HLS)
                path.endsWith(".mpd") -> PlatformAdapter(SourceType.DASH)
                else -> PlatformAdapter(SourceType.WEB)
            }
        }
    }
}