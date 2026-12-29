package com.example.twoaccmess.live.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.twoaccmess.live.source.PlatformAdapter
import com.example.twoaccmess.live.source.SourceType
import com.example.twoaccmess.live.ui.theme.LiveQuadBackground
import com.example.twoaccmess.live.ui.theme.LiveQuadMuted
import com.example.twoaccmess.live.ui.theme.LiveQuadSurfaceHigh
import com.example.twoaccmess.live.ui.theme.LiveQuadText
import com.example.twoaccmess.live.ui.theme.LiveQuadWarning
import com.example.twoaccmess.live.webview.PlatformWebViewManager
import com.example.twoaccmess.live.webview.WebPageStatus

/**
 * Màn hình đăng nhập TikTok dùng chung, hiển thị đè toàn màn hình (không dùng Dialog
 * window nên không còn lớp mờ của app phía sau).
 *
 * WebView dùng cùng CookieManager với 4 ô nên chỉ cần đăng nhập một lần. Luồng Google
 * OAuth mở cửa sổ phụ được hiển thị ngay trên màn hình này; đóng cửa sổ phụ an toàn.
 */
@Composable
fun PlatformLoginDialog(
    manager: PlatformWebViewManager,
    type: SourceType = SourceType.TIKTOK_WEB,
    onDismiss: () -> Unit,
    onLoggedIn: () -> Unit,
) {
    val states by manager.states.collectAsStateWithLifecycle()
    val popup by manager.loginPopup.collectAsStateWithLifecycle()
    val loginState = states[PlatformWebViewManager.LOGIN_SLOT]
    var sawLoginPage by remember { mutableStateOf(false) }
    var completed by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        // Đánh dấu ngay từ lúc mở: nếu phiên đã có, TikTok chuyển thẳng về trang chủ
        // trước khi kịp quan sát trạng thái showingLogin = true.
        sawLoginPage = true
        manager.openLogin(PlatformWebViewManager.LOGIN_SLOT, type)
    }

    val currentUrl = loginState?.currentUrl
    LaunchedEffect(loginState?.showingLogin, currentUrl) {
        // Đọc trực tiếp StateFlow: openLogin đổi showingLogin = true ngay trước khi
        // effect này chạy, nên loginState của composition có thể còn là bản cũ.
        val liveState = manager.stateOf(PlatformWebViewManager.LOGIN_SLOT)
        if (liveState.showingLogin) sawLoginPage = true
        if (!completed && sawLoginPage && !liveState.showingLogin &&
            PlatformAdapter.of(type).isPlatformUrl(liveState.currentUrl)
        ) {
            completed = true
            onLoggedIn()
        }
    }

    BackHandler {
        if (popup != null) {
            manager.closeLoginPopup()
        } else {
            onDismiss()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LiveQuadBackground),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Đăng nhập ${type.shortLabel}",
                        color = LiveQuadText,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Một lần dùng chung cho các ô ${type.shortLabel} trên lưới",
                        color = LiveQuadMuted,
                        fontSize = 9.sp,
                    )
                }
                TextButton(onClick = onDismiss) {
                    Text("Đóng", color = LiveQuadMuted, fontSize = 12.sp)
                }
            }
            Text(
                text = "Google thường chặn đăng nhập trong WebView. Nếu đăng nhập Google xong vẫn quay lại trang này, " +
                    "hãy dùng email/số điện thoại/QR. LiveQuad không đọc cookie/mật khẩu; phiên do WebView lưu cục bộ.",
                color = LiveQuadMuted,
                fontSize = 9.sp,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            )
            val statusLine = when (loginState?.status) {
                WebPageStatus.ERROR -> loginState?.errorMessage ?: "Không tải được trang đăng nhập."
                WebPageStatus.CRASHED -> "WebView đã dừng. Bấm Tải lại để tạo lại trang."
                WebPageStatus.LOADING -> "Đang tải trang đăng nhập… ${loginState?.progress ?: 0}%"
                WebPageStatus.LOADED_OTHER_PAGE -> "Đang ở trang đăng nhập (${type.shortLabel})."
                else -> "Đang chuẩn bị trang đăng nhập…"
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = statusLine,
                    color = if (loginState?.status == WebPageStatus.ERROR) {
                        LiveQuadWarning
                    } else {
                        LiveQuadMuted
                    },
                    fontSize = 9.sp,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { manager.openLogin(PlatformWebViewManager.LOGIN_SLOT, type) }) {
                    Text("Tải lại", color = LiveQuadMuted, fontSize = 11.sp)
                }
            }

            val popupView = popup
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                AndroidView(
                    factory = { manager.obtain(PlatformWebViewManager.LOGIN_SLOT) },
                    modifier = Modifier.fillMaxSize(),
                )

                if (popupView != null) {
                    key(popupView) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.White),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(LiveQuadSurfaceHigh)
                                    .padding(horizontal = 10.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Cửa sổ đăng nhập",
                                    color = LiveQuadText,
                                    fontSize = 10.sp,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = { manager.closeLoginPopup() }) {
                                    Text("Đóng", color = LiveQuadMuted, fontSize = 10.sp)
                                }
                            }
                            AndroidView(
                                factory = { popupView },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(
                    text = "Nếu màn hình bị đen hoặc không tự quay về LIVE, bấm nút bên dưới.",
                    color = LiveQuadMuted,
                    fontSize = 9.sp,
                )
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = onLoggedIn,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(50),
                ) {
                    Text("Đã đăng nhập xong · quay về LIVE", fontSize = 12.sp)
                }
            }
        }
    }
}
