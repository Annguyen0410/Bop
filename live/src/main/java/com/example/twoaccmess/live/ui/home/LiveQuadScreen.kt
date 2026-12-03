package com.example.twoaccmess.live.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.exoplayer.ExoPlayer
import com.example.twoaccmess.live.diagnostics.LoadLevel
import com.example.twoaccmess.live.ui.components.AddLiveActions
import com.example.twoaccmess.live.ui.components.Glyph
import com.example.twoaccmess.live.ui.components.GlyphButton
import com.example.twoaccmess.live.ui.components.ControlIcon
import com.example.twoaccmess.live.ui.components.ExpandedTileInfo
import com.example.twoaccmess.live.ui.components.LiveTile
import com.example.twoaccmess.live.ui.components.TileActions
import com.example.twoaccmess.live.ui.theme.LiveQuadBackground
import com.example.twoaccmess.live.ui.theme.LiveQuadCyan
import com.example.twoaccmess.live.ui.theme.LiveQuadMuted
import com.example.twoaccmess.live.ui.theme.LiveQuadSurfaceHigh
import com.example.twoaccmess.live.ui.theme.LiveQuadText
import com.example.twoaccmess.live.ui.theme.LiveQuadViolet
import com.example.twoaccmess.live.ui.theme.LiveQuadWarning
import com.example.twoaccmess.live.viewmodel.LiveQuadUiState
import com.example.twoaccmess.live.webview.PlatformWebViewManager
import com.example.twoaccmess.live.webview.WebSlotState

class HomeActions(
    val openSettings: () -> Unit = {},
    val openAddLive: (Int?) -> Unit = { _ -> },
    val closeSlot: (Int) -> Unit = {},
    val reloadSlot: (Int) -> Unit = {},
    val togglePause: (Int) -> Unit = {},
    val toggleAudio: (Int) -> Unit = {},
    val setVolume: (Int, Float) -> Unit = { _, _ -> },
    val expand: (Int) -> Unit = {},
    val collapse: () -> Unit = {},
    val closeAll: () -> Unit = {},
    val saveNow: () -> Unit = {},
    val webBack: (Int) -> Unit = {},
    val webLogin: (Int) -> Unit = {},
    val toggleWebMute: (Int) -> Unit = {},
    val toggleWebLayout: (Int) -> Unit = {},
    val consumeMessage: () -> Unit = {},
)

@Composable
fun LiveQuadScreen(
    uiState: LiveQuadUiState,
    webStates: Map<Int, WebSlotState>,
    webViewManager: PlatformWebViewManager?,
    playerProvider: (Int) -> ExoPlayer?,
    actions: HomeActions,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(uiState.message) {
        val message = uiState.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        actions.consumeMessage()
    }

    val tileActions = remember(actions, webViewManager) {
        TileActions(
            onAdd = { actions.openAddLive(it) },
            onClose = actions.closeSlot,
            onReload = actions.reloadSlot,
            onTogglePause = actions.togglePause,
            onToggleAudio = actions.toggleAudio,
            onExpand = actions.expand,
            onCollapse = actions.collapse,
            onSetVolume = actions.setVolume,
            onWebBack = actions.webBack,
            onWebLogin = actions.webLogin,
            onToggleWebMute = actions.toggleWebMute,
        )
    }

    Scaffold(
        modifier = modifier,
        containerColor = LiveQuadBackground,
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = LiveQuadSurfaceHigh,
                    contentColor = LiveQuadText,
                )
            }
        },
        topBar = {
            LiveQuadTopBar(uiState = uiState, actions = actions)
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .padding(horizontal = 10.dp),
        ) {
            LoadBanner(uiState = uiState, actions = actions)

            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                val zoomed = uiState.zoomedSlotState
                if (zoomed != null && zoomed.source != null) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(onClick = actions.collapse) {
                                Glyph(ControlIcon.GRID, tint = LiveQuadCyan)
                                Spacer(Modifier.width(6.dp))
                                Text("Quay lại 2×2", color = LiveQuadCyan, fontSize = 12.sp)
                            }
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = "Chế độ một ô",
                                color = LiveQuadMuted,
                                fontSize = 10.sp,
                            )
                        }
                        ExpandedTileInfo(
                            slot = zoomed,
                            webState = webStates[zoomed.index],
                            onToggleCommentLayout = { actions.toggleWebLayout(zoomed.index) },
                        )
                        LiveTile(
                            slot = zoomed,
                            audible = uiState.audibleSlots.contains(zoomed.index),
                            webState = webStates[zoomed.index],
                            webViewManager = webViewManager,
                            playerProvider = playerProvider,
                            reloadToken = uiState.webReloadTokens[zoomed.index] ?: 0,
                            expanded = true,
                            actions = tileActions,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(bottom = 6.dp),
                        )
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            for (index in 0..1) {
                                LiveTile(
                                    slot = uiState.slots[index],
                                    audible = uiState.audibleSlots.contains(index),
                                    webState = webStates[index],
                                    webViewManager = webViewManager,
                                    playerProvider = playerProvider,
                                    reloadToken = uiState.webReloadTokens[index] ?: 0,
                                    expanded = false,
                                    actions = tileActions,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            for (index in 2..3) {
                                LiveTile(
                                    slot = uiState.slots[index],
                                    audible = uiState.audibleSlots.contains(index),
                                    webState = webStates[index],
                                    webViewManager = webViewManager,
                                    playerProvider = playerProvider,
                                    reloadToken = uiState.webReloadTokens[index] ?: 0,
                                    expanded = false,
                                    actions = tileActions,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = "WebView hiển thị trạng thái tải trang, không khẳng định video đang phát. " +
                    "Nút loa tắt/bật tiếng riêng từng ô WebView, video vẫn tiếp tục.",
                color = LiveQuadMuted,
                fontSize = 9.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(vertical = 5.dp),
            )
        }
    }
}

@Composable
private fun LiveQuadTopBar(
    uiState: LiveQuadUiState,
    actions: HomeActions,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    Brush.linearGradient(listOf(LiveQuadViolet, LiveQuadCyan)),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "LQ",
                color = Color(0xFF0B0C10),
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "LiveQuad",
                color = LiveQuadText,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "${uiState.occupiedCount}/4 nguồn · " +
                    if (uiState.settings.singleAudioOnly) "1 nguồn âm thanh" else "nhiều nguồn âm thanh",
                color = LiveQuadMuted,
                fontSize = 9.sp,
            )
        }
        GlyphButton(
            icon = ControlIcon.SAVE,
            contentDescription = "Lưu danh sách livestream",
            onClick = actions.saveNow,
            background = LiveQuadSurfaceHigh,
            size = 30.dp,
        )
        Spacer(Modifier.width(6.dp))
        GlyphButton(
            icon = ControlIcon.SETTINGS,
            contentDescription = "Cài đặt",
            onClick = actions.openSettings,
            background = LiveQuadSurfaceHigh,
            size = 30.dp,
        )
        Spacer(Modifier.width(8.dp))
        Button(
            onClick = { actions.openAddLive(null) },
            shape = RoundedCornerShape(50),
            contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = LiveQuadViolet,
                contentColor = Color(0xFF0B0C10),
            ),
        ) {
            Glyph(ControlIcon.ADD, tint = Color(0xFF0B0C10))
            Spacer(Modifier.width(4.dp))
            Text("Add Live", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun LoadBanner(
    uiState: LiveQuadUiState,
    actions: HomeActions,
) {
    val decision = uiState.resourceDecision
    val capabilities = uiState.capabilities
    val showDecodeHint = capabilities != null &&
        capabilities.recommendedSlotCount < 4 &&
        decision.level == LoadLevel.NORMAL

    if (!decision.isDegraded && !showDecodeHint) return

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (decision.isDegraded) {
                    LiveQuadWarning.copy(alpha = 0.13f)
                } else {
                    LiveQuadSurfaceHigh
                },
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = decision.reason ?: "Thiết bị báo tối đa ${capabilities?.recommendedSlotCount} luồng video đồng thời.",
                color = if (decision.isDegraded) LiveQuadWarning else LiveQuadMuted,
                fontSize = 10.sp,
            )
            if (decision.isDegraded) {
                Text(
                    text = "Đang cho phép tối đa ${decision.maxConcurrentNativePlayers} luồng native.",
                    color = LiveQuadMuted,
                    fontSize = 9.sp,
                )
            }
        }
        TextButton(onClick = actions.openSettings) {
            Text("Kiểm tra", color = LiveQuadCyan, fontSize = 10.sp)
        }
    }
}
