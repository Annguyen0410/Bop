package com.example.twoaccmess.live.source

sealed interface SourceBuildResult {
    data class Ready(val source: StreamSource) : SourceBuildResult
    data class Rejected(val message: String) : SourceBuildResult
}

/**
 * Điểm vào duy nhất để biến dữ liệu người dùng nhập thành [StreamSource] hợp lệ.
 */
class StreamRepository(
    private val validator: StreamValidator = StreamValidator(),
    private val hlsAdapter: HlsStreamAdapter = HlsStreamAdapter(),
) {

    fun build(type: SourceType, rawUrl: String, label: String? = null): SourceBuildResult {
        return when (val validation = validator.validate(type, rawUrl)) {
            is UrlValidation.Invalid -> SourceBuildResult.Rejected(validation.reason)
            is UrlValidation.Valid -> {
                val finalLabel = label?.trim()?.takeIf { it.isNotEmpty() }
                    ?: when {
                        // Bốn loại WebView dùng nhãn theo nền tảng của chính URL đó.
                        type.isWeb -> PlatformAdapter.of(type).defaultLabel(validation.normalizedUrl)
                        else -> hlsAdapter.defaultLabel(validation.normalizedUrl)
                    }
                SourceBuildResult.Ready(
                    StreamSource(
                        type = type,
                        url = validation.normalizedUrl,
                        label = finalLabel,
                    ),
                )
            }
        }
    }
}
