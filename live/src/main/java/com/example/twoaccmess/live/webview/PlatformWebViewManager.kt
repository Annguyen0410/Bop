package com.example.twoaccmess.live.webview

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Message
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.example.twoaccmess.live.source.PlatformAdapter
import com.example.twoaccmess.live.source.SourceType
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class WebPageStatus {
    IDLE,
    LOADING,
    LOADED_LIVE_PAGE,
    LOADED_OTHER_PAGE,
    LOGIN_REQUIRED,
    ERROR,
    CRASHED,
}

data class WebSlotState(
    val status: WebPageStatus = WebPageStatus.IDLE,
    val progress: Int = 0,
    val title: String? = null,
    val errorMessage: String? = null,
    val currentUrl: String? = null,
    /** True khi WebView đang mở trang đăng nhập theo yêu cầu của người dùng. */
    val showingLogin: Boolean = false,
    /** True khi âm thanh của riêng WebView này bị tắt (video vẫn phát). */
    val muted: Boolean = false,
    /** False khi ô đang dùng layout mobile để thử gửi bình luận. */
    val desktopLayout: Boolean = true,
    /** Tăng khi WebView được tạo lại (renderer crash) để Compose gắn lại instance mới. */
    val generation: Long = 0L,
)

/**
 * Quản lý một WebView độc lập cho mỗi ô.
 *
 * Giới hạn được tôn trọng có chủ đích:
 * - Không inject JavaScript, không chặn request, không trích xuất URL stream.
 * - Chỉ báo "trang đã tải"; KHÔNG báo "đang phát" vì WebView không cung cấp
 *   thông tin đó và TikTok có thể chặn phát nhiều LIVE cùng lúc.
 * - Khi TikTok yêu cầu đăng nhập, chỉ mở trang đăng nhập chính thức để người dùng
 *   tự đăng nhập; ứng dụng không đọc cookie hay tự động hoá biểu mẫu.
 */
class PlatformWebViewManager(
    private val context: android.content.Context,
) {

    private val webViews = mutableMapOf<Int, WebView>()
    private val requestedUrls = mutableMapOf<Int, String>()
    private val loadedUrls = mutableMapOf<Int, String>()
    // Nền tảng của từng ô: chỉ rõ khi mở trang đăng nhập, còn lại suy ra từ URL đã tải.
    private val slotTypes = mutableMapOf<Int, SourceType>()
    private val loginUrls = mutableMapOf<Int, String>()
    private val loginMode = mutableSetOf<Int>()
    private var generationCounter = 0L
    private var singleAudioOnly = true
    private var desktopLiveLayout = true
    private val slotDesktopOverrides = mutableMapOf<Int, Boolean>()
    private var audibleWebViewIndex: Int? = null

    private val _states = MutableStateFlow<Map<Int, WebSlotState>>(emptyMap())
    val states: StateFlow<Map<Int, WebSlotState>> = _states.asStateFlow()

    private val _loginPopup = MutableStateFlow<WebView?>(null)
    val loginPopup: StateFlow<WebView?> = _loginPopup.asStateFlow()
    private var retiredLoginPopup: WebView? = null

    /** WebView trên máy có hỗ trợ tắt tiếng từng instance (WebKit MUTE_AUDIO) hay không. */
    val muteSupported: Boolean = WebViewFeature.isFeatureSupported(WebViewFeature.MUTE_AUDIO)

    /**
     * WebView mặc định có token "wv" nên Google thường chặn OAuth với lỗi
     * "disallowed_useragent". Dùng UA cùng nhân Chrome nhưng bỏ token WebView để trang
     * đăng nhập chính thức hiển thị đúng; không can thiệp nội dung/JS của trang.
     */
    private val chromeUserAgent: String by lazy {
        WebSettings.getDefaultUserAgent(context)
            .replace("; wv", "")
            .replace(Regex(" Version/[0-9.]+"), "")
            .replace(Regex(" Build/[^;)]+"), "")
            .trim()
    }

    /**
     * TikTok mobile web thường trả trang kênh/preview cho `/@user/live`; phải chạm
     * vào video mới vào phòng LIVE. Các ô LIVE dùng UA desktop Chrome để yêu cầu
     * TikTok trả layout desktop, nơi URL LIVE mở thẳng phòng và có chat. Đây chỉ là
     * thay đổi User-Agent của trình duyệt; không inject JS, không đọc/trích xuất stream.
     * Màn hình đăng nhập vẫn dùng [chromeUserAgent] để OAuth hoạt động ổn định.
     */
    private val desktopLiveUserAgent: String by lazy {
        val chromeMajor = Regex("Chrome/([0-9]+)")
            .find(WebSettings.getDefaultUserAgent(context))
            ?.groupValues
            ?.getOrNull(1)
            ?: "120"
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) " +
            "AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/$chromeMajor.0.0.0 Safari/537.36"
    }

    /**
     * TikTok desktop dùng layout rộng tối thiểu khoảng 960 CSS px. Trong lưới 2×2,
     * nếu để 100% thì mép phải/khung chat bị cắt. Tính scale theo cạnh ngắn của màn
     * hình để trang vừa bề rộng ô; màn hình đăng nhập không bị ảnh hưởng.
     */
    private val liveFitScale: Int by lazy {
        val metrics = context.resources.displayMetrics
        val smallestSideDp = minOf(metrics.widthPixels, metrics.heightPixels) / metrics.density
        val tileWidthDp = (smallestSideDp / 2f) - 16f
        ((tileWidthDp / 960f) * 100f).roundToInt().coerceIn(15, 100)
    }

    private fun isDesktopLayout(index: Int): Boolean =
        slotDesktopOverrides[index] ?: desktopLiveLayout

    private fun liveUserAgent(index: Int): String =
        if (index == LOGIN_SLOT || !isDesktopLayout(index)) {
            chromeUserAgent
        } else {
            desktopLiveUserAgent
        }

    /**
     * Bật chế độ một nguồn tiếng cho WebView. Khi bật tiếng một ô, các ô còn lại
     * được mute trước; video của chúng vẫn phát và không giành audio focus.
     */
    fun setSingleAudioOnly(enabled: Boolean) {
        if (singleAudioOnly == enabled) return
        singleAudioOnly = enabled
        if (enabled) enforceSingleAudio()
    }

    /**
     * Chuyển giữa layout desktop (mở thẳng phòng LIVE) và layout mobile (vừa màn hình,
     * thuận tiện đọc/gửi chat hơn). TikTok desktop có bề rộng tối thiểu khoảng 960 CSS px
     * nên không thể vừa một ô dọc mà vẫn giữ nguyên kích thước chữ.
     *
     * Các WebView đang mở được đổi User-Agent và tải lại URL đã yêu cầu; phiên đăng nhập
     * vẫn dùng chung CookieManager. Không có JavaScript can thiệp vào trang TikTok.
     */
    fun setDesktopLiveLayout(enabled: Boolean) {
        if (desktopLiveLayout == enabled) return
        desktopLiveLayout = enabled
        slotDesktopOverrides.clear()
        webViews.forEach { (index, webView) ->
            if (index == LOGIN_SLOT) return@forEach
            webView.settings.userAgentString = liveUserAgent(index)
            webView.settings.useWideViewPort = true
            webView.settings.loadWithOverviewMode = true
            if (enabled) {
                webView.setInitialScale(liveFitScale)
            } else {
                webView.setInitialScale(0)
            }
            if (index in loginMode) return@forEach
            val url = requestedUrls[index] ?: return@forEach
            webView.loadUrl(url)
            updateState(index) {
                it.copy(
                    status = WebPageStatus.LOADING,
                    progress = 0,
                    errorMessage = null,
                    currentUrl = url,
                    desktopLayout = enabled,
                )
            }
        }
    }

    /**
     * Chuyển riêng một ô sang layout mobile để thử gửi bình luận, trong khi các ô
     * còn lại vẫn giữ desktop. Dùng cùng UA mobile với màn hình đăng nhập; đây chỉ
     * là thay đổi User-Agent/scale của WebView, không can thiệp nội dung TikTok.
     */
    fun setSlotDesktopLayout(index: Int, desktop: Boolean) {
        if (index < 0 || isDesktopLayout(index) == desktop) return
        slotDesktopOverrides[index] = desktop
        updateState(index) { it.copy(desktopLayout = desktop) }

        val webView = webViews[index] ?: return
        webView.settings.userAgentString = liveUserAgent(index)
        webView.settings.useWideViewPort = true
        webView.settings.loadWithOverviewMode = true
        if (desktop) {
            webView.setInitialScale(liveFitScale)
        } else {
            webView.setInitialScale(0)
        }
        if (index in loginMode) return
        val url = requestedUrls[index] ?: return
        webView.loadUrl(url)
        updateState(index) {
            it.copy(
                status = WebPageStatus.LOADING,
                progress = 0,
                errorMessage = null,
                currentUrl = url,
                desktopLayout = desktop,
            )
        }
    }

    /** Đổi layout của một ô giữa desktop và mobile (dùng cho nút Bình luận). */
    fun toggleSlotDesktopLayout(index: Int) {
        setSlotDesktopLayout(index, !isDesktopLayout(index))
    }

    /**
     * Chuyển quyền tiếng giữa các WebView. Khi bật tiếng một ô, mute các ô khác
     * TRƯỚC rồi mới bật tiếng ô này để không có khoảnh khắc hai WebView cùng
     * giành audio focus (TikTok có thể pause video khi mất focus).
     */
    fun toggleMute(index: Int) {
        val currentlyMuted = _states.value[index]?.muted ?: false
        if (singleAudioOnly && index >= 0) {
            if (currentlyMuted) {
                muteOtherWebViews(index)
                audibleWebViewIndex = index
                setMuted(index, false)
            } else {
                setMuted(index, true)
                if (audibleWebViewIndex == index) audibleWebViewIndex = null
            }
            return
        }
        setMuted(index, !currentlyMuted)
    }

    fun setMuted(index: Int, muted: Boolean) {
        updateState(index) { it.copy(muted = muted) }
        applyMute(index, muted)
    }

    /** Trả về WebView đang có cho ô, hoặc tạo mới. Instance được tái sử dụng qua recomposition. */
    fun obtain(index: Int): WebView {
        val existing = ensureWebView(index)
        // AndroidView cần nhận lại instance khi Compose gắn lại (ví dụ đổi ô phóng to).
        (existing.parent as? ViewGroup)?.removeView(existing)
        return existing
    }

    /**
     * Lấy WebView để nạp URL mà không tháo nó khỏi cây view hiện tại. Chỉ dùng
     * [obtain] từ factory của AndroidView; nếu gọi openLogin/loadUrl sau khi Compose
     * đã gắn WebView mà lại dùng obtain, WebView sẽ bị gỡ khỏi màn hình và trang
     * vẫn tải nhưng người dùng chỉ thấy một vùng đen.
     */
    private fun ensureWebView(index: Int): WebView {
        webViews[index]?.let { return it }
        val created = createWebView(index)
        webViews[index] = created
        if (index >= 0) {
            updateState(index) { it.copy(desktopLayout = isDesktopLayout(index)) }
        }
        if (index >= 0 && singleAudioOnly) {
            val audible = audibleWebViewIndex
            if (audible == null || audible !in webViews || audible == index) {
                audibleWebViewIndex = index
                setMuted(index, false)
            } else {
                setMuted(index, true)
            }
        } else {
            applyMute(index, _states.value[index]?.muted ?: false)
        }
        return created
    }

    fun loadIfNeeded(index: Int, url: String, type: SourceType? = null) {
        requestedUrls[index] = url
        // Ưu tiên loại nguồn người dùng đã chọn (ví dụ trang web bất kỳ có URL YouTube)
        // thay vì suy lại từ URL; chỉ detect khi không có loại nguồn.
        slotTypes[index] = type ?: PlatformAdapter.detect(url).type
        // Đang ở trang đăng nhập: không kéo WebView về link LIVE khi recomposition.
        if (index in loginMode) return
        if (webViews[index]?.url == url) {
            loadedUrls[index] = url
            return
        }
        if (loadedUrls[index] == url && webViews[index] != null) return
        loadedUrls[index] = url
        ensureWebView(index).loadUrl(url)
        updateState(index) {
            it.copy(
                status = WebPageStatus.LOADING,
                errorMessage = null,
                progress = 0,
                currentUrl = url,
            )
        }
    }

    /**
     * Mở trang đăng nhập TikTok trong chính ô này. Sau khi đăng nhập xong, người dùng
     * bấm "Tải lại" để quay lại link LIVE ban đầu.
     */
    /** Nền tảng của một ô: chỉ rõ khi mở đăng nhập, còn lại suy ra từ URL đã tải. */
    private fun platformOf(index: Int): PlatformAdapter =
        slotTypes[index]?.let { PlatformAdapter.of(it) }
            ?: PlatformAdapter.detect(loadedUrls[index] ?: requestedUrls[index])

    /**
     * Trang đăng nhập của ô: theo nền tảng đã chỉ rõ, mặc định theo URL hiện tại.
     * Với trang web bất kỳ (không có trang đăng nhập chung) dùng chính URL nguồn của ô;
     * trả về chuỗi rỗng nếu không có URL nào để tải.
     */
    private fun loginUrlFor(index: Int): String {
        val explicit = loginUrls[index]
        if (!explicit.isNullOrBlank()) return explicit
        val platformLogin = platformOf(index).loginUrl
        if (platformLogin.isNotBlank()) return platformLogin
        return requestedUrls[index] ?: loadedUrls[index] ?: ""
    }

    /**
     * Mở trang đăng nhập chính thức của nền tảng trong chính ô này. Sau khi đăng nhập
     * xong, người dùng bấm "Tải lại" để quay lại link LIVE ban đầu.
     */
    fun openLogin(index: Int, type: SourceType? = null) {
        if (index == LOGIN_SLOT) closeLoginPopup()
        if (type != null) slotTypes[index] = type
        val platformLogin = (type?.let { PlatformAdapter.of(it) } ?: platformOf(index)).loginUrl
        // Trang web bất kỳ không có trang đăng nhập chung: mở lại chính URL nguồn của ô
        // để người dùng tự đăng nhập trên trang đó. Không bao giờ tải URL rỗng.
        val loginUrl = platformLogin.ifBlank {
            requestedUrls[index] ?: loadedUrls[index] ?: ""
        }
        if (loginUrl.isBlank()) {
            loginMode -= index
            loginUrls.remove(index)
            return
        }
        loginMode += index
        loginUrls[index] = loginUrl
        loadedUrls[index] = loginUrl
        ensureWebView(index).loadUrl(loginUrl)
        updateState(index) {
            it.copy(
                status = WebPageStatus.LOADING,
                progress = 0,
                errorMessage = null,
                currentUrl = loginUrl,
                showingLogin = true,
            )
        }
    }

    /**
     * Tải lại trang LIVE đã yêu cầu (thoát khỏi chế độ đăng nhập). Nếu renderer WebView
     * đã chết, tạo instance mới và tăng [WebSlotState.generation] để Compose gắn lại.
     */
    fun reload(index: Int) {
        loginMode -= index
        loginUrls.remove(index)
        val url = requestedUrls[index] ?: webViews[index]?.url ?: return
        loadedUrls.remove(index)

        val existing = webViews[index]
        if (existing == null) {
            generationCounter += 1L
            updateState(index) {
                it.copy(
                    status = WebPageStatus.LOADING,
                    progress = 0,
                    currentUrl = url,
                    generation = generationCounter,
                )
            }
            loadedUrls[index] = url
            ensureWebView(index).loadUrl(url)
            return
        }

        updateState(index) {
            it.copy(
                status = WebPageStatus.LOADING,
                errorMessage = null,
                progress = 0,
                showingLogin = false,
            )
        }
        existing.loadUrl(url)
    }

    fun goBack(index: Int): Boolean {
        val webView = webViews[index] ?: return false
        if (!webView.canGoBack()) return false
        webView.goBack()
        return true
    }

    fun stateOf(index: Int): WebSlotState = _states.value[index] ?: WebSlotState()

    fun destroy(index: Int) {
        if (index == LOGIN_SLOT) closeLoginPopup()
        requestedUrls.remove(index)
        loadedUrls.remove(index)
        loginUrls.remove(index)
        slotTypes.remove(index)
        loginMode -= index
        slotDesktopOverrides.remove(index)
        val wasAudible = index >= 0 && audibleWebViewIndex == index
        if (wasAudible) audibleWebViewIndex = null
        val webView = webViews.remove(index) ?: run {
            _states.update { it - index }
            return
        }
        (webView.parent as? ViewGroup)?.removeView(webView)
        runCatching {
            webView.stopLoading()
            webView.loadUrl(aboutBlank)
            webView.destroy()
        }
        _states.update { it - index }
        if (wasAudible && singleAudioOnly) {
            val next = webViews.keys.filter { it >= 0 }.minOrNull()
            if (next != null) {
                audibleWebViewIndex = next
                setMuted(next, false)
            }
        }
    }

    fun destroyAll() {
        closeLoginPopup()
        retiredLoginPopup?.let { popup -> runCatching { popup.destroy() } }
        retiredLoginPopup = null
        webViews.keys.toList().forEach { destroy(it) }
    }

    // JavaScript là yêu cầu bắt buộc của các trang web chính thức (TikTok/YouTube/Facebook…);
    // ứng dụng không thêm JavaScript bridge hay inject mã vào trang.
    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView(index: Int): WebView {
        val webView = WebView(context)
        webView.layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        )
        webView.setBackgroundColor(Color.BLACK)

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            allowFileAccess = false
            allowContentAccess = false
            setGeolocationEnabled(false)
            cacheMode = WebSettings.LOAD_DEFAULT
            useWideViewPort = true
            loadWithOverviewMode = true
            // Bật pinch-to-zoom cho trang LIVE; ẩn nút +/- để không che nội dung.
            // Màn hình đăng nhập giữ cử chỉ mặc định; popup OAuth không đổi.
            setSupportZoom(true)
            builtInZoomControls = index != LOGIN_SLOT
            displayZoomControls = false
            // Chỉ màn hình đăng nhập cần cửa sổ phụ cho luồng OAuth của Google.
            setSupportMultipleWindows(index == LOGIN_SLOT)
            javaScriptCanOpenWindowsAutomatically = index == LOGIN_SLOT
            // Ô LIVE mặc định dùng UA desktop để TikTok trả phòng LIVE thay vì preview mobile.
            // Chế độ Bình luận của một ô dùng UA mobile giống màn hình đăng nhập.
            // Màn hình đăng nhập bỏ token wv để Google OAuth không chặn.
            userAgentString = liveUserAgent(index)
        }
        if (index != LOGIN_SLOT && isDesktopLayout(index)) {
            webView.setInitialScale(liveFitScale)
        }

        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest,
            ): Boolean {
                // Không cho WebView của từng ô tự mở Google/Apple/Facebook: các luồng
                // này cần cửa sổ phụ OAuth và chỉ màn hình đăng nhập chung xử lý.
                if (index != LOGIN_SLOT && isExternalAuthHost(request.url.host)) return true
                // Chặn intent://, snssdk://... để WebView không hiện trang lỗi khi TikTok
                // cố mở ứng dụng ngoài trong lúc đăng nhập hoặc xem LIVE.
                val scheme = request.url.scheme?.lowercase(Locale.US)
                return scheme != "http" && scheme != "https"
            }

            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                if (index !in loginMode && PlatformAdapter.detect(url).isLoginUrl(url)) {
                    updateState(index) {
                        it.copy(
                            status = WebPageStatus.LOGIN_REQUIRED,
                            progress = 0,
                            errorMessage = null,
                            currentUrl = url,
                        )
                    }
                    return
                }
                updateState(index) {
                    it.copy(
                        status = WebPageStatus.LOADING,
                        progress = 0,
                        errorMessage = null,
                        currentUrl = url,
                    )
                }
            }

            override fun onPageFinished(view: WebView, url: String?) {
                if (index in loginMode &&
                    _loginPopup.value == null &&
                    (url.isNullOrBlank() || url.startsWith("about:", ignoreCase = true))
                ) {
                    // Một số luồng OAuth đóng cửa sổ phụ và để lại about:blank.
                    // Quay lại trang đăng nhập thay vì để màn hình đen.
                    val retryLoginUrl = loginUrlFor(index)
                    if (retryLoginUrl.isBlank()) {
                        // Không có trang đăng nhập để tải (trang web không có URL nguồn).
                        loginMode -= index
                        return
                    }
                    updateState(index) {
                        it.copy(
                            status = WebPageStatus.LOADING,
                            progress = 0,
                            currentUrl = retryLoginUrl,
                            errorMessage = null,
                            showingLogin = true,
                        )
                    }
                    view.loadUrl(retryLoginUrl)
                    return
                }
                if (index in loginMode) {
                    // Đang trong luồng đăng nhập do người dùng mở: hiển thị trang bình thường,
                    // không phủ overlay LOGIN_REQUIRED lên form đăng nhập.
                    if (platformOf(index).isLoginUrl(url) || !platformOf(index).isPlatformUrl(url)) {
                        updateState(index) {
                            it.copy(
                                status = WebPageStatus.LOADED_OTHER_PAGE,
                                progress = 100,
                                currentUrl = url ?: it.currentUrl,
                                errorMessage = null,
                                showingLogin = true,
                            )
                        }
                        return
                    }
                    // Đã rời trang đăng nhập TikTok → thoát chế độ đăng nhập.
                    // Compose sẽ gọi loadIfNeeded để quay lại link LIVE đã yêu cầu.
                    loginMode -= index
                    if (index == LOGIN_SLOT) {
                        flushCookies()
                        closeLoginPopup()
                    }
                } else if (platformOf(index).isLoginUrl(url)) {
                    updateState(index) {
                        it.copy(
                            status = WebPageStatus.LOGIN_REQUIRED,
                            progress = 100,
                            currentUrl = url ?: it.currentUrl,
                            errorMessage = null,
                            showingLogin = false,
                        )
                    }
                    return
                }

                val livePage = platformOf(index).isLivePageUrl(url)
                updateState(index) {
                    it.copy(
                        status = if (livePage) {
                            WebPageStatus.LOADED_LIVE_PAGE
                        } else {
                            WebPageStatus.LOADED_OTHER_PAGE
                        },
                        progress = 100,
                        currentUrl = url ?: it.currentUrl,
                        errorMessage = null,
                        showingLogin = false,
                    )
                }
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: WebResourceError,
            ) {
                if (!request.isForMainFrame) return
                updateState(index) {
                    it.copy(
                        status = WebPageStatus.ERROR,
                        errorMessage = "${error.description} (mã ${error.errorCode})",
                    )
                }
            }

            override fun onReceivedHttpError(
                view: WebView,
                request: WebResourceRequest,
                errorResponse: WebResourceResponse,
            ) {
                if (!request.isForMainFrame) return
                val statusCode = errorResponse.statusCode
                if (statusCode < 400) return
                val platformName = platformOf(index).type.shortLabel
                val isGoogleAuth = request.url.host?.contains("google.", ignoreCase = true) == true
                if (index in loginMode && isGoogleAuth) {
                    updateState(index) {
                        it.copy(
                            status = WebPageStatus.ERROR,
                            errorMessage = "Google chặn đăng nhập trong WebView (HTTP $statusCode). " +
                                "Hãy dùng email hoặc số điện thoại trong trang đăng nhập $platformName.",
                        )
                    }
                    return
                }
                if ((statusCode == 401 || statusCode == 403) && index !in loginMode) {
                    updateState(index) {
                        it.copy(
                            status = WebPageStatus.LOGIN_REQUIRED,
                            errorMessage = "$platformName yêu cầu đăng nhập hoặc chặn truy cập (HTTP $statusCode). " +
                                "Bấm Đăng nhập để mở trang đăng nhập chính thức.",
                        )
                    }
                    return
                }
                updateState(index) {
                    it.copy(
                        status = WebPageStatus.ERROR,
                        errorMessage = if (statusCode == 429) {
                            "$platformName giới hạn số lần truy cập (HTTP 429). Chờ vài phút rồi tải lại."
                        } else {
                            "Trang trả về HTTP $statusCode."
                        },
                    )
                }
            }

            override fun onRenderProcessGone(
                view: WebView,
                detail: RenderProcessGoneDetail,
            ): Boolean {
                loadedUrls.remove(index)
                loginMode -= index
                webViews.remove(index)
                if (index == LOGIN_SLOT) closeLoginPopup()
                generationCounter += 1L
                updateState(index) {
                    it.copy(
                        status = WebPageStatus.CRASHED,
                        generation = generationCounter,
                        errorMessage = "Tiến trình WebView đã dừng (thường do thiếu RAM khi mở nhiều LIVE). " +
                            "Nhấn Tải lại để tạo lại trang.",
                    )
                }
                runCatching { view.destroy() }
                return true
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onCreateWindow(
                view: WebView,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message,
            ): Boolean {
                if (index != LOGIN_SLOT) return false
                val transport = resultMsg.obj as? WebView.WebViewTransport ?: return false
                closeLoginPopup()
                val popup = createLoginPopup(view)
                _loginPopup.value = popup
                transport.webView = popup
                resultMsg.sendToTarget()
                return true
            }

            override fun onProgressChanged(view: WebView, newProgress: Int) {
                if (newProgress >= 100) return
                updateState(index) { state ->
                    if (state.status == WebPageStatus.ERROR ||
                        state.status == WebPageStatus.CRASHED ||
                        state.status == WebPageStatus.LOGIN_REQUIRED
                    ) {
                        state
                    } else {
                        state.copy(status = WebPageStatus.LOADING, progress = newProgress)
                    }
                }
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (title.isNullOrBlank()) return
                updateState(index) { it.copy(title = title) }
            }
        }

        return webView
    }

    /** Ghi cookie xuống đĩa để phiên TikTok còn sau khi tiến trình bị dừng. */
    fun flushCookies() {
        runCatching { CookieManager.getInstance().flush() }
    }

    /**
     * Đóng cửa sổ đăng nhập phụ (Google OAuth). Không destroy ngay vì Compose có thể
     * còn giữ AndroidView; instance được dọn khi mở cửa sổ mới hoặc khi thoát app.
     */
    fun closeLoginPopup() {
        val popup = _loginPopup.value ?: return
        _loginPopup.value = null
        (popup.parent as? ViewGroup)?.removeView(popup)
        runCatching { popup.stopLoading() }
        retiredLoginPopup?.let { old -> runCatching { old.destroy() } }
        retiredLoginPopup = popup
    }

    // JavaScript cần cho trang đăng nhập/OAuth chính thức; không có JavaScript bridge nào được thêm.
    @SuppressLint("SetJavaScriptEnabled")
    private fun createLoginPopup(mainView: WebView): WebView {
        val popup = WebView(context)
        popup.setBackgroundColor(Color.WHITE)
        popup.layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT,
        )
        popup.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            allowFileAccess = false
            allowContentAccess = false
            setGeolocationEnabled(false)
            cacheMode = WebSettings.LOAD_DEFAULT
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = false
            displayZoomControls = false
            setSupportMultipleWindows(false)
            javaScriptCanOpenWindowsAutomatically = false
            userAgentString = chromeUserAgent
        }
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(popup, true)

        var sawExternalAuth = false
        var completionScheduled = false

        fun finishExternalLogin(delayMs: Long, closeNow: Boolean) {
            if (completionScheduled) {
                if (closeNow) closeLoginPopup()
                return
            }
            completionScheduled = true
            if (closeNow) closeLoginPopup()
            flushCookies()
            // Chờ TikTok ghi cookie/hoàn tất redirect rồi mới đóng popup và tải lại
            // WebView chính. Đóng ngay sau onPageFinished có thể cắt mất callback.
            mainView.postDelayed({
                if (!closeNow) {
                    if (_loginPopup.value !== popup && _loginPopup.value != null) {
                        return@postDelayed
                    }
                    closeLoginPopup()
                }
                flushCookies()
                if (mainView === webViews[LOGIN_SLOT] && mainView.parent != null) {
                    val retryLoginUrl = loginUrlFor(LOGIN_SLOT)
                    if (retryLoginUrl.isNotBlank()) mainView.loadUrl(retryLoginUrl)
                }
            }, delayMs)
        }

        popup.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                if (url.isNullOrBlank() || url.startsWith("about:", ignoreCase = true)) return
                if (!platformOf(LOGIN_SLOT).isPlatformUrl(url)) {
                    sawExternalAuth = true
                }
            }

            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest,
            ): Boolean {
                val scheme = request.url.scheme?.lowercase(Locale.US)
                return scheme != "http" && scheme != "https"
            }

            override fun onPageFinished(view: WebView, url: String?) {
                if (url.isNullOrBlank() || url.startsWith("about:", ignoreCase = true)) return
                if (!platformOf(LOGIN_SLOT).isPlatformUrl(url)) {
                    // Đã đi qua trang xác thực của bên thứ ba (hoặc trang ngoài khác).
                    sawExternalAuth = true
                    return
                }
                if (sawExternalAuth) {
                    // Sau Google, TikTok có thể trả về /passport/.../auth/callback
                    // hoặc /login?redirect...; cả hai đều là URL TikTok. Trước đây
                    // callback bị nhận nhầm là trang login nên popup không đóng và
                    // app không reload dù cookie đã được đặt.
                    finishExternalLogin(2_000L, closeNow = false)
                }
            }

            override fun onRenderProcessGone(
                view: WebView,
                detail: RenderProcessGoneDetail,
            ): Boolean {
                closeLoginPopup()
                runCatching { view.destroy() }
                return true
            }
        }

        popup.webChromeClient = object : WebChromeClient() {
            override fun onCloseWindow(window: WebView) {
                if (window !== _loginPopup.value) return
                // Popup có thể đóng ngay sau khi Google đặt cookie mà không kịp
                // điều hướng sang TikTok. Tải lại trang login ở WebView chính để
                // TikTok tự chuyển về trang chủ nếu phiên đã hợp lệ.
                if (sawExternalAuth) {
                    finishExternalLogin(1_000L, closeNow = true)
                } else {
                    closeLoginPopup()
                }
            }
        }

        return popup
    }

    private fun isExternalAuthHost(host: String?): Boolean {
        val h = host?.lowercase(Locale.US).orEmpty()
        return h == "accounts.google.com" ||
            h.endsWith(".google.com") ||
            h == "appleid.apple.com" ||
            h == "www.facebook.com" ||
            h == "m.facebook.com"
    }

    private fun muteOtherWebViews(except: Int) {
        webViews.keys
            .filter { it >= 0 && it != except }
            .forEach { setMuted(it, true) }
    }

    /** Giữ tối đa một WebView có tiếng khi chế độ một nguồn âm thanh vừa được bật. */
    private fun enforceSingleAudio() {
        if (!singleAudioOnly) return
        val liveIndices = webViews.keys.filter { it >= 0 }
        if (liveIndices.isEmpty()) {
            audibleWebViewIndex = null
            return
        }
        val current = audibleWebViewIndex
            ?.takeIf { it in liveIndices && _states.value[it]?.muted != true }
            ?: liveIndices.sorted().firstOrNull { _states.value[it]?.muted != true }
        if (current == null) {
            audibleWebViewIndex = null
            return
        }
        audibleWebViewIndex = current
        liveIndices.forEach { setMuted(it, it != current) }
    }

    // Đã kiểm tra muteSupported (WebViewFeature.MUTE_AUDIO) ngay bên dưới trước khi gọi API.
    @SuppressLint("RequiresFeature")
    private fun applyMute(index: Int, muted: Boolean) {
        if (!muteSupported) return
        val webView = webViews[index] ?: return
        WebViewCompat.setAudioMuted(webView, muted)
    }

    private fun updateState(index: Int, transform: (WebSlotState) -> WebSlotState) {
        _states.update { current ->
            current + (index to transform(current[index] ?: WebSlotState()))
        }
    }

    companion object {
        /** Slot ảo dành riêng cho màn hình đăng nhập dùng chung. */
        const val LOGIN_SLOT = -1

        private const val aboutBlank = "about:blank"
    }
}
