package com.example.twoaccmess.live.source

import java.net.URI
import java.util.Locale

/**
 * Chuyển thông tin nguồn HLS/DASH thành dữ liệu Media3 cần (MIME hint + nhãn hiển thị).
 * Không chứa logic Android để có thể kiểm thử bằng unit test.
 */
class HlsStreamAdapter {

    fun mediaMimeType(type: SourceType): String? = when (type) {
        SourceType.HLS -> "application/x-mpegURL"
        SourceType.DASH -> "application/dash+xml"
        // Các loại WebView không có MIME luồng native.
        else -> null
    }

    fun defaultLabel(url: String): String {
        val uri = runCatching { URI(url) }.getOrNull()
        val host = uri?.host?.lowercase(Locale.US) ?: return "Luồng native"
        val lastSegment = uri.path.orEmpty()
            .split('/')
            .lastOrNull { it.isNotBlank() }
            ?.substringBefore('?')
            ?.substringBeforeLast('.', missingDelimiterValue = "")
            .orEmpty()
        val format = if (url.lowercase(Locale.US).contains(".mpd")) "DASH" else "HLS"
        return if (lastSegment.isNotBlank()) "$host · $lastSegment ($format)" else "$host ($format)"
    }
}
