package com.example.twoaccmess.live.webview

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.example.twoaccmess.live.source.SourceType

/**
 * Gắn WebView của một ô vào Compose. WebView được giữ trong [PlatformWebViewManager]
 * nên không bị tạo lại khi recomposition hoặc khi phóng to/thu nhỏ.
 * [generation] thay đổi sau khi renderer WebView chết → Compose gắn instance mới.
 */
@Composable
fun LiveWebViewTile(
    slotIndex: Int,
    sourceType: SourceType,
    url: String,
    manager: PlatformWebViewManager,
    reloadToken: Int,
    generation: Long,
    modifier: Modifier = Modifier,
) {
    key(slotIndex, generation) {
        AndroidView(
            factory = { manager.obtain(slotIndex) },
            modifier = modifier,
            update = { manager.loadIfNeeded(slotIndex, url, sourceType) },
        )
    }

    LaunchedEffect(reloadToken) {
        if (reloadToken > 0) manager.reload(slotIndex)
    }
}
