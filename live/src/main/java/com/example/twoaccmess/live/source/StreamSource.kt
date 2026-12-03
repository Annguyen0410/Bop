package com.example.twoaccmess.live.source

/**
 * Nguồn phát được hỗ trợ. Bốn loại WEB phát trong WebView (trang LIVE chính thức của từng
 * nền tảng), hai loại còn lại dùng Media3 ExoPlayer cho luồng HLS/DASH mà người dùng có
 * quyền truy cập. Từ Bop 2.5.0 lưới có thể trộn nhiều nền tảng: một ô TikTok, một ô
 * YouTube, một ô Facebook, một ô trang web bất kỳ.
 */
enum class SourceType(
    val title: String,
    val shortLabel: String,
) {
    TIKTOK_WEB("TikTok · trang LIVE chính thức", "TikTok"),
    YOUTUBE_WEB("YouTube · trang LIVE chính thức", "YouTube"),
    FACEBOOK_WEB("Facebook · video/LIVE chính thức", "Facebook"),
    WEB("Trang web khác · Instagram, Kick, Twitch…", "Web"),
    HLS("HLS · Media3 ExoPlayer", "HLS"),
    DASH("DASH · Media3 ExoPlayer", "DASH"),
    ;

    /** True khi nguồn được phát bằng ExoPlayer (Media3) thay vì WebView. */
    val isNative: Boolean
        get() = this == HLS || this == DASH

    /** True khi nguồn phát trong WebView của trang chính thức. */
    val isWeb: Boolean
        get() = !isNative

    companion object {
        /** Các lựa chọn người dùng thấy trong hộp thoại Thêm LIVE, theo thứ tự hiển thị. */
        val CHOICES: List<SourceType> = listOf(TIKTOK_WEB, YOUTUBE_WEB, FACEBOOK_WEB, WEB, HLS, DASH)
    }
}

/** Một livestream đã được kiểm tra URL và sẵn sàng gán vào một ô. */
data class StreamSource(
    val type: SourceType,
    val url: String,
    val label: String,
)