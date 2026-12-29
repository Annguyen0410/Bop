package com.example.twoaccmess.live.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.exoplayer.ExoPlayer
import com.example.twoaccmess.live.playback.NativePlaybackStatus
import com.example.twoaccmess.live.source.SourceType
import com.example.twoaccmess.live.source.StreamSource
import com.example.twoaccmess.live.source.PlatformAdapter
import com.example.twoaccmess.live.ui.theme.LiveQuadBackground
import com.example.twoaccmess.live.ui.theme.LiveQuadCyan
import com.example.twoaccmess.live.ui.theme.LiveQuadDanger
import com.example.twoaccmess.live.ui.theme.LiveQuadMuted
import com.example.twoaccmess.live.ui.theme.LiveQuadOutline
import com.example.twoaccmess.live.ui.theme.LiveQuadSuccess
import com.example.twoaccmess.live.ui.theme.LiveQuadText
import com.example.twoaccmess.live.ui.theme.LiveQuadWarning
import com.example.twoaccmess.live.viewmodel.SlotUiState
import com.example.twoaccmess.live.webview.LiveWebViewTile
import com.example.twoaccmess.live.webview.PlatformWebViewManager
import com.example.twoaccmess.live.webview.WebPageStatus
import com.example.twoaccmess.live.webview.WebSlotState

class TileActions(
    val onAdd: (Int) -> Unit = {},
    val onClose: (Int) -> Unit = {},
    val onReload: (Int) -> Unit = {},
    val onTogglePause: (Int) -> Unit = {},
    val onToggleAudio: (Int) -> Unit = {},
    val onExpand: (Int) -> Unit = {},
    val onCollapse: () -> Unit = {},
    val onSetVolume: (Int, Float) -> Unit = { _, _ -> },
    val onWebBack: (Int) -> Unit = {},
    val onWebLogin: (Int) -> Unit = {},
    val onToggleWebMute: (Int) -> Unit = {},
)

@Composable
fun LiveTile(
    slot: SlotUiState,
    audible: Boolean,
    webState: WebSlotState?,
    webViewManager: PlatformWebViewManager?,
    playerProvider: (Int) -> ExoPlayer?,
    reloadToken: Int,
    expanded: Boolean,
    actions: TileActions,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(if (expanded) 20.dp else 16.dp)
    val source = slot.source
    Box(
        modifier = modifier
            .clip(shape)
            .background(Color.Black)
            .border(1.dp, LiveQuadOutline.copy(alpha = 0.7f), shape),
    ) {
        if (source == null) {
            EmptyTileContent(slot.index, actions)
        } else {
            // Mọi nguồn web (TikTok/YouTube/Facebook/trang khác) đều phát trong WebView;
            // chỉ HLS/DASH mới dùng ExoPlayer native.
            if (source.type.isWeb) {
                WebContent(
                    slotIndex = slot.index,
                    source = source,
                    webState = webState,
                    webViewManager = webViewManager,
                    reloadToken = reloadToken,
                    actions = actions,
                )
            } else {
                NativeContent(
                    slot = slot,
                    playerProvider = playerProvider,
                    actions = actions,
                )
            }
            if (!expanded) {
                TopOverlay(
                    slot = slot,
                    source = source,
                    webState = webState,
                    expanded = false,
                    actions = actions,
                    modifier = Modifier.align(Alignment.TopStart),
                )
            }
            BottomOverlay(
                slot = slot,
                source = source,
                audible = audible,
                webState = webState,
                webMuteSupported = webViewManager?.muteSupported == true,
                expanded = expanded,
                actions = actions,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

/**
 * Thông tin nguồn của ô đang phóng to, đặt dưới hàng "Quay lại 2×2" thay vì
 * phủ lên trang TikTok. Nhờ vậy phần trên của trang LIVE không bị che và người
 * dùng vẫn thấy rõ số ô, nguồn và cảnh báo link chia sẻ.
 */
@Composable
fun ExpandedTileInfo(
    slot: SlotUiState,
    webState: WebSlotState?,
    modifier: Modifier = Modifier,
    onToggleCommentLayout: () -> Unit = {},
) {
    val source = slot.source ?: return
    val (statusText, statusColor) = statusFor(slot, source, webState)
    val mobileCommentMode = webState?.desktopLayout == false
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NumberBadge(number = slot.index + 1)
            Spacer(Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = source.label,
                    color = LiveQuadText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = sourceSubtitle(source),
                    color = LiveQuadMuted,
                    fontSize = 9.sp,
                    maxLines = 1,
                )
            }
            if (source.type == SourceType.TIKTOK_WEB) {
                TextButton(
                    onClick = onToggleCommentLayout,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    modifier = Modifier.height(28.dp),
                ) {
                    Text(
                        text = if (mobileCommentMode) "Xem desktop" else "Bình luận",
                        color = LiveQuadCyan,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        StatusPill(label = statusText, color = statusColor)
    }
}

@Composable
private fun EmptyTileContent(index: Int, actions: TileActions) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        NumberBadge(number = index + 1, color = LiveQuadMuted)
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Ô ${index + 1}",
            color = LiveQuadText,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = "Chưa có livestream",
            color = LiveQuadMuted,
            fontSize = 10.sp,
        )
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = { actions.onAdd(index) },
            shape = RoundedCornerShape(50),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, LiveQuadOutline),
        ) {
            Glyph(ControlIcon.ADD, tint = LiveQuadText)
            Spacer(Modifier.width(6.dp))
            Text("Thêm live", fontSize = 11.sp, color = LiveQuadText)
        }
    }
}

@Composable
private fun NativeContent(
    slot: SlotUiState,
    playerProvider: (Int) -> ExoPlayer?,
    actions: TileActions,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        AndroidView(
            factory = { context -> VideoSurfaceContainer(context) },
            modifier = Modifier.fillMaxSize(),
            onRelease = { container -> container.detachPlayer() },
            update = { container ->
                container.attachPlayer(playerProvider(slot.index))
                val native = slot.native
                container.aspectRatio = if (native.videoWidth > 0 && native.videoHeight > 0) {
                    native.videoWidth.toFloat() / native.videoHeight
                } else {
                    16f / 9f
                }
            },
        )

        when (slot.native.status) {
            NativePlaybackStatus.BUFFERING -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = LiveQuadCyan,
                )
            }

            NativePlaybackStatus.ERROR,
            NativePlaybackStatus.RETRYING,
            NativePlaybackStatus.PAUSED,
            NativePlaybackStatus.STOPPED,
            NativePlaybackStatus.IDLE,
            NativePlaybackStatus.ENDED,
            -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = statusTitle(slot),
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                    slot.native.errorMessage?.let { message ->
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = message,
                            color = LiveQuadMuted,
                            fontSize = 9.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                    if (slot.native.status == NativePlaybackStatus.ERROR) {
                        TextButton(onClick = { actions.onReload(slot.index) }) {
                            Text("Thử lại", fontSize = 11.sp)
                        }
                    }
                }
            }

            NativePlaybackStatus.PLAYING -> Unit
        }
    }
}

@Composable
private fun WebContent(
    slotIndex: Int,
    source: StreamSource,
    webState: WebSlotState?,
    webViewManager: PlatformWebViewManager?,
    reloadToken: Int,
    actions: TileActions,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        if (webViewManager == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("WebView không khả dụng", color = LiveQuadMuted, fontSize = 11.sp)
            }
        } else {
            LiveWebViewTile(
                slotIndex = slotIndex,
                sourceType = source.type,
                url = source.url,
                manager = webViewManager,
                reloadToken = reloadToken,
                generation = webState?.generation ?: 0L,
                modifier = Modifier.fillMaxSize(),
            )
        }

        val state = webState ?: WebSlotState()
        if (state.status == WebPageStatus.LOADING || state.status == WebPageStatus.IDLE) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = LiveQuadCyan,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (state.status == WebPageStatus.IDLE) {
                            "Chưa tải trang"
                        } else {
                            "Đang tải trang ${state.progress}%"
                        },
                        color = Color.White,
                        fontSize = 9.sp,
                    )
                }
            }
        }
        if (state.status == WebPageStatus.ERROR ||
            state.status == WebPageStatus.CRASHED ||
            state.status == WebPageStatus.LOGIN_REQUIRED
        ) {
            val loginBlocked = state.status == WebPageStatus.LOGIN_REQUIRED
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        if (loginBlocked) {
                            LiveQuadBackground
                        } else {
                            Color.Black.copy(alpha = 0.72f)
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                // Chặn thao tác xuyên xuống WebView: chỉ còn nút Đăng nhập
                // (màn hình chung) và Tải lại, tránh đăng nhập nhầm trong ô.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                )
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = when (state.status) {
                            WebPageStatus.CRASHED -> "WebView đã dừng"
                            WebPageStatus.LOGIN_REQUIRED -> "${source.type.shortLabel} yêu cầu đăng nhập"
                            else -> "Không tải được trang"
                        },
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                    val overlayMessage = state.errorMessage ?: if (
                        state.status == WebPageStatus.LOGIN_REQUIRED
                    ) {
                        "Bấm Đăng nhập để mở màn hình chung. Trang ${source.type.shortLabel} bên dưới đã được ẩn."
                    } else {
                        null
                    }
                    if (overlayMessage != null) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = overlayMessage,
                            color = LiveQuadMuted,
                            fontSize = 9.sp,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                    if (state.status == WebPageStatus.LOGIN_REQUIRED) {
                        TextButton(onClick = { actions.onWebLogin(slotIndex) }) {
                            Text("Đăng nhập", fontSize = 11.sp)
                        }
                    }
                    TextButton(onClick = { actions.onReload(slotIndex) }) {
                        Text("Tải lại", fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun TopOverlay(
    slot: SlotUiState,
    source: StreamSource,
    webState: WebSlotState?,
    expanded: Boolean,
    actions: TileActions,
    modifier: Modifier = Modifier,
) {
    val (statusText, statusColor) = statusFor(slot, source, webState)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent),
                ),
            )
            .padding(horizontal = 8.dp, vertical = 7.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NumberBadge(number = slot.index + 1)
            Spacer(Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = source.label,
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = sourceSubtitle(source),
                    color = LiveQuadMuted,
                    fontSize = 9.sp,
                    maxLines = 1,
                )
            }
            GlyphButton(
                icon = if (expanded) ControlIcon.COLLAPSE else ControlIcon.EXPAND,
                contentDescription = if (expanded) {
                    "Quay lại chế độ 2x2"
                } else {
                    "Phóng to ô ${slot.index + 1}"
                },
                onClick = {
                    if (expanded) actions.onCollapse() else actions.onExpand(slot.index)
                },
                size = 26.dp,
            )
        }
        Spacer(Modifier.height(4.dp))
        StatusPill(label = statusText, color = statusColor)
    }
}

@Composable
private fun BottomOverlay(
    slot: SlotUiState,
    source: StreamSource,
    audible: Boolean,
    webState: WebSlotState?,
    webMuteSupported: Boolean,
    expanded: Boolean,
    actions: TileActions,
    modifier: Modifier = Modifier,
) {
    var volume by remember(slot.index) { mutableFloatStateOf(1f) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)),
                ),
            )
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (slot.isNative) {
            val active = slot.native.isActive
            GlyphButton(
                icon = if (active) ControlIcon.PAUSE else ControlIcon.PLAY,
                contentDescription = if (active) {
                    "Tạm dừng ô ${slot.index + 1}"
                } else {
                    "Tiếp tục ô ${slot.index + 1}"
                },
                onClick = { actions.onTogglePause(slot.index) },
                size = 28.dp,
            )
            Spacer(Modifier.width(5.dp))
            GlyphButton(
                icon = if (audible) ControlIcon.SOUND_ON else ControlIcon.SOUND_MUTED,
                contentDescription = if (audible) {
                    "Tắt tiếng ô ${slot.index + 1}"
                } else {
                    "Bật tiếng ô ${slot.index + 1}"
                },
                onClick = { actions.onToggleAudio(slot.index) },
                tint = if (audible) LiveQuadCyan else Color.White,
                size = 28.dp,
            )
            Spacer(Modifier.width(5.dp))
        }

        if (source.type.isWeb && webMuteSupported) {
            val muted = webState?.muted == true
            GlyphButton(
                icon = if (muted) ControlIcon.SOUND_MUTED else ControlIcon.SOUND_ON,
                contentDescription = if (muted) {
                    "Bật tiếng ô ${slot.index + 1}"
                } else {
                    "Tắt tiếng ô ${slot.index + 1}"
                },
                onClick = { actions.onToggleWebMute(slot.index) },
                tint = if (muted) Color.White else LiveQuadCyan,
                size = 28.dp,
            )
            Spacer(Modifier.width(5.dp))
        }

        if (source.type.isWeb && expanded) {
            GlyphButton(
                icon = ControlIcon.BACK,
                contentDescription = "Quay lại trang trước trong ô ${slot.index + 1}",
                onClick = { actions.onWebBack(slot.index) },
                size = 28.dp,
            )
            Spacer(Modifier.width(5.dp))
        }

        GlyphButton(
            icon = ControlIcon.RELOAD,
            contentDescription = "Tải lại ô ${slot.index + 1}",
            onClick = { actions.onReload(slot.index) },
            size = 28.dp,
        )

        if (expanded && slot.isNative && audible) {
            Spacer(Modifier.width(10.dp))
            Slider(
                value = volume,
                onValueChange = {
                    volume = it
                    actions.onSetVolume(slot.index, it)
                },
                modifier = Modifier
                    .weight(1f)
                    .height(24.dp),
                colors = SliderDefaults.colors(
                    thumbColor = LiveQuadCyan,
                    activeTrackColor = LiveQuadCyan,
                    inactiveTrackColor = LiveQuadOutline,
                ),
            )
        } else {
            Spacer(Modifier.weight(1f))
        }

        Spacer(Modifier.width(6.dp))
        GlyphButton(
            icon = ControlIcon.CLOSE,
            contentDescription = "Đóng ô ${slot.index + 1}",
            onClick = { actions.onClose(slot.index) },
            size = 28.dp,
        )
    }
}

private fun sourceSubtitle(source: StreamSource): String =
    if (source.type == SourceType.TIKTOK_WEB) {
        "TikTok · trang chính thức"
    } else {
        source.type.shortLabel
    }

private fun statusTitle(slot: SlotUiState): String {
    if (slot.pausedByGovernor) return "Tạm dừng để giảm tải"
    return when (slot.native.status) {
        NativePlaybackStatus.IDLE -> "Chưa có player"
        NativePlaybackStatus.BUFFERING -> "Đang kết nối…"
        NativePlaybackStatus.PLAYING -> "Đang phát"
        NativePlaybackStatus.PAUSED -> "Đã tạm dừng"
        NativePlaybackStatus.STOPPED -> "Đã dừng"
        NativePlaybackStatus.ENDED -> "Luồng đã kết thúc"
        NativePlaybackStatus.RETRYING -> "Đang tự kết nối lại…"
        NativePlaybackStatus.ERROR -> "Lỗi phát"
    }
}

private fun statusFor(
    slot: SlotUiState,
    source: StreamSource,
    webState: WebSlotState?,
): Pair<String, Color> {
    if (source.type.isWeb) {
        val state = webState ?: WebSlotState()
        val adapter = PlatformAdapter.of(source.type)
        val label = source.type.shortLabel
        return when (state.status) {
            WebPageStatus.IDLE -> "Chưa tải trang" to LiveQuadMuted
            WebPageStatus.LOADING -> "Đang tải trang ${state.progress}%" to LiveQuadWarning
            WebPageStatus.LOADED_LIVE_PAGE -> if (adapter.isShareLink(source.url)) {
                "Đã mở link chia sẻ · kiểm tra đúng phòng LIVE" to LiveQuadWarning
            } else {
                "Trang LIVE đã tải · không xác định được trạng thái phát" to LiveQuadCyan
            }
            WebPageStatus.LOADED_OTHER_PAGE -> if (state.showingLogin) {
                "Đang ở trang đăng nhập $label" to LiveQuadWarning
            } else {
                "Đã tải trang (không phải LIVE)" to LiveQuadMuted
            }
            WebPageStatus.LOGIN_REQUIRED -> "Cần đăng nhập $label" to LiveQuadWarning
            WebPageStatus.ERROR -> "Lỗi tải trang" to LiveQuadDanger
            WebPageStatus.CRASHED -> "WebView đã dừng" to LiveQuadDanger
        }
    }
    if (slot.pausedByGovernor) {
        return "Tạm dừng · giảm tải thiết bị" to LiveQuadWarning
    }
    return when (slot.native.status) {
        NativePlaybackStatus.IDLE -> "Chưa kết nối" to LiveQuadMuted
        NativePlaybackStatus.BUFFERING -> "Đang kết nối…" to LiveQuadWarning
        NativePlaybackStatus.PLAYING -> "Đang phát" to LiveQuadSuccess
        NativePlaybackStatus.PAUSED -> "Đã tạm dừng" to LiveQuadMuted
        NativePlaybackStatus.STOPPED -> "Đã dừng" to LiveQuadMuted
        NativePlaybackStatus.ENDED -> "Luồng đã kết thúc" to LiveQuadMuted
        NativePlaybackStatus.RETRYING -> "Đang tự kết nối lại…" to LiveQuadWarning
        NativePlaybackStatus.ERROR -> "Lỗi phát" to LiveQuadDanger
    }
}
