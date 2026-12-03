package com.example.twoaccmess.live.source

import java.net.URI
import java.net.URISyntaxException
import java.util.Locale

sealed interface UrlValidation {
    data class Valid(val normalizedUrl: String) : UrlValidation
    data class Invalid(val reason: String) : UrlValidation
}

/**
 * Kiểm tra URL trước khi đưa vào WebView hoặc ExoPlayer.
 *
 * Chấp nhận:
 * - TikTok: trang LIVE `https://www.tiktok.com/@user/live` (kèm query), link chia sẻ
 *   `vm.tiktok.com`, `vt.tiktok.com`, `www.tiktok.com/t/...`, và cả đoạn text chia sẻ
 *   có chứa link (URL đầu tiên sẽ được tách ra).
 * - HLS: URL kết thúc bằng `.m3u8`.
 * - DASH: URL kết thúc bằng `.mpd`.
 *
 * Validator không bao giờ cố gắng trích xuất luồng video từ TikTok.
 */
class StreamValidator {

    fun validate(type: SourceType, rawUrl: String): UrlValidation {
        val candidate = extractUrl(rawUrl)
            ?: return if (rawUrl.isBlank()) {
                UrlValidation.Invalid("Nhập URL livestream trước khi kết nối.")
            } else {
                UrlValidation.Invalid("Không tìm thấy URL hợp lệ trong nội dung đã dán.")
            }

        if (candidate.any { it.isWhitespace() }) {
            return UrlValidation.Invalid("URL không được chứa khoảng trắng.")
        }

        val uri = try {
            URI(candidate)
        } catch (_: URISyntaxException) {
            return UrlValidation.Invalid("URL không hợp lệ. Kiểm tra lại các ký tự đặc biệt.")
        }

        val scheme = uri.scheme?.lowercase(Locale.US)
        if (scheme != "https" && scheme != "http") {
            return UrlValidation.Invalid("Chỉ hỗ trợ URL http hoặc https.")
        }
        if (uri.userInfo != null) {
            return UrlValidation.Invalid("URL không được chứa thông tin đăng nhập.")
        }

        val host = uri.host?.lowercase(Locale.US).orEmpty()
        if (host.isEmpty() || (!host.contains('.') && host != "localhost" && host != "127.0.0.1")) {
            return UrlValidation.Invalid("URL thiếu tên miền hợp lệ.")
        }
        if (scheme == "http" && host != "localhost" && host != "127.0.0.1") {
            return UrlValidation.Invalid("Dùng https:// cho nguồn phát trên Internet (http chỉ dành cho máy chủ nội bộ).")
        }

        return when (type) {
            SourceType.TIKTOK_WEB -> validateLivePath(host, uri, "tiktok.com", TIKTOK_HINT)
            SourceType.YOUTUBE_WEB -> validateYouTube(host, uri)
            SourceType.FACEBOOK_WEB -> validateFacebook(host, uri)
            // Trang web bất kỳ (Instagram, Kick, Twitch…): đã qua kiểm tra scheme/host ở trên.
            SourceType.WEB -> UrlValidation.Valid(uri.toString())
            SourceType.HLS -> validatePath(uri, ".m3u8", "HLS", "https://ví-dụ.com/live/stream.m3u8")
            SourceType.DASH -> validatePath(uri, ".mpd", "DASH", "https://ví-dụ.com/live/manifest.mpd")
        }
    }

    /**
     * Suy ra loại nguồn từ URL người dùng dán, để hộp thoại Thêm LIVE tự chọn đúng nền tảng.
     * Trả về null khi không tìm thấy URL.
     */
    fun detect(rawUrl: String): SourceType? {
        val candidate = extractUrl(rawUrl) ?: return null
        val host = runCatching { URI(candidate).host }.getOrNull()?.lowercase(Locale.US).orEmpty()
        val path = runCatching { URI(candidate).path }.getOrNull()?.lowercase(Locale.US).orEmpty()
        return when {
            host == "tiktok.com" || host.endsWith(".tiktok.com") -> SourceType.TIKTOK_WEB
            host == "youtube.com" || host.endsWith(".youtube.com") || host == "youtu.be" -> SourceType.YOUTUBE_WEB
            host == "facebook.com" || host.endsWith(".facebook.com") || host == "fb.watch" || host == "fb.me" ->
                SourceType.FACEBOOK_WEB
            path.endsWith(".m3u8") -> SourceType.HLS
            path.endsWith(".mpd") -> SourceType.DASH
            else -> SourceType.WEB
        }
    }

    private fun validateLivePath(host: String, uri: URI, domain: String, hint: String): UrlValidation {
        if (host != domain && !host.endsWith(".$domain")) {
            return UrlValidation.Invalid("Ô này chỉ nhận link $domain. $hint")
        }

        val segments = uri.path.orEmpty().split('/').filter { it.isNotBlank() }
        val isLivePath = segments.size >= 2 &&
            segments[0].startsWith("@") &&
            segments[0].length > 1 &&
            segments[1].equals("live", ignoreCase = true)
        val isShortHost = host == "vm.tiktok.com" || host == "vt.tiktok.com"
        val isShortPath = segments.size >= 2 && segments[0].equals("t", ignoreCase = true)

        if (isLivePath || isShortHost || isShortPath) {
            return UrlValidation.Valid(uri.toString())
        }
        return UrlValidation.Invalid("Đây không phải link LIVE. $hint")
    }

    private fun validateYouTube(host: String, uri: URI): UrlValidation {
        val isYouTube = host == "youtube.com" || host.endsWith(".youtube.com") || host == "youtu.be"
        if (!isYouTube) {
            return UrlValidation.Invalid(
                "Ô này chỉ nhận link YouTube. Dán link dạng https://www.youtube.com/@kênh/live " +
                    "hoặc https://www.youtube.com/watch?v=…",
            )
        }
        val segments = uri.path.orEmpty().split('/').filter { it.isNotBlank() }
        val isLivePath = segments.size >= 2 &&
            segments[0].startsWith("@") &&
            segments[1].equals("live", ignoreCase = true)
        val isWatch = segments.isNotEmpty() &&
            (segments[0].equals("watch", ignoreCase = true) ||
                segments[0].equals("live", ignoreCase = true) ||
                segments[0].equals("shorts", ignoreCase = true))
        val isShortHost = host == "youtu.be"
        if (isLivePath || isWatch || isShortHost) {
            return UrlValidation.Valid(uri.toString())
        }
        return UrlValidation.Invalid(
            "Đây không phải link video/LIVE YouTube. Dùng https://www.youtube.com/@kênh/live " +
                "hoặc link youtube.com/watch?v=…",
        )
    }

    private fun validateFacebook(host: String, uri: URI): UrlValidation {
        val isFacebook = host == "facebook.com" || host.endsWith(".facebook.com") ||
            host == "fb.watch" || host == "fb.me"
        if (!isFacebook) {
            return UrlValidation.Invalid(
                "Ô này chỉ nhận link Facebook. Dán link video/LIVE hoặc link chia sẻ fb.watch/…",
            )
        }
        val shareHost = host == "fb.watch" || host == "fb.me"
        val segments = uri.path.orEmpty().split('/').filter { it.isNotBlank() }
        val isVideoPath = segments.any {
            it.equals("videos", ignoreCase = true) ||
                it.equals("video", ignoreCase = true) ||
                it.equals("watch", ignoreCase = true) ||
                it.equals("reel", ignoreCase = true) ||
                it.equals("reels", ignoreCase = true) ||
                it.equals("live", ignoreCase = true) ||
                it.equals("share", ignoreCase = true) ||
                it.equals("posts", ignoreCase = true)
        }
        if (shareHost || isVideoPath) {
            return UrlValidation.Valid(uri.toString())
        }
        return UrlValidation.Invalid(
            "Đây không phải link video/LIVE Facebook. Dùng link dạng facebook.com/…/videos/… " +
                "hoặc link chia sẻ fb.watch/…",
        )
    }

    private fun validatePath(
        uri: URI,
        extension: String,
        format: String,
        example: String,
    ): UrlValidation {
        val path = uri.path.orEmpty().lowercase(Locale.US)
        if (!path.endsWith(extension)) {
            return UrlValidation.Invalid("Nguồn $format cần URL kết thúc bằng $extension (ví dụ: $example).")
        }
        return UrlValidation.Valid(uri.toString())
    }

    /**
     * Tách URL đầu tiên khỏi nội dung người dùng dán. TikTok share sheet thường sao chép
     * cả câu mô tả kèm link, nên chỉ lấy phần `https://…`.
     */
    private fun extractUrl(raw: String): String? {
        val text = raw.trim()
        if (text.isEmpty()) return null
        val match = URL_PATTERN.find(text)
        if (match != null) {
            return match.value.trimEnd('.', ',', ')', ']', '}', '"', '\'', '!', ';')
        }
        return if (text.none { it.isWhitespace() }) text else null
    }

    private companion object {
        const val TIKTOK_HINT =
            "Dán link dạng https://www.tiktok.com/@ten-nguoi-dung/live hoặc link đã sao chép từ TikTok (vm.tiktok.com/…)."

        val URL_PATTERN = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)
    }
}
