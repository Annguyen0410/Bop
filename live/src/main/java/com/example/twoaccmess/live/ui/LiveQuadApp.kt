package com.example.twoaccmess.live.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.exoplayer.ExoPlayer
import com.example.twoaccmess.live.source.SourceType
import kotlinx.coroutines.delay
import com.example.twoaccmess.live.ui.components.AddLiveActions
import com.example.twoaccmess.live.ui.components.AddLiveDialog
import com.example.twoaccmess.live.ui.components.PlatformLoginDialog
import com.example.twoaccmess.live.ui.home.HomeActions
import com.example.twoaccmess.live.ui.home.LiveQuadScreen
import com.example.twoaccmess.live.ui.settings.SettingsActions
import com.example.twoaccmess.live.ui.settings.SettingsScreen
import com.example.twoaccmess.live.viewmodel.AppScreen
import com.example.twoaccmess.live.viewmodel.LiveQuadViewModel
import com.example.twoaccmess.live.webview.PlatformWebViewManager
import com.example.twoaccmess.live.webview.WebPageStatus

@Composable
fun LiveQuadApp(
    viewModel: LiveQuadViewModel,
    webViewManager: PlatformWebViewManager,
    playerProvider: (Int) -> ExoPlayer?,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val webStates by webViewManager.states.collectAsStateWithLifecycle()
    var loginType by remember { mutableStateOf<SourceType?>(null) }
    var reloadAfterLogin by remember { mutableStateOf(false) }
    var autoLoginOpened by remember { mutableStateOf(false) }

    // Chuyển setting "một nguồn âm thanh" xuống WebView để tự mute ô cũ khi
    // bật tiếng ô mới; video ô cũ vẫn phát thay vì bị audio focus pause.
    LaunchedEffect(uiState.settings.singleAudioOnly) {
        webViewManager.setSingleAudioOnly(uiState.settings.singleAudioOnly)
    }

    // Đổi giữa TikTok desktop (mở thẳng LIVE) và mobile (vừa màn hình, dễ chat).
    // Manager sẽ tải lại các ô hiện có để áp dụng User-Agent mới.
    LaunchedEffect(uiState.settings.desktopWebLayout) {
        webViewManager.setDesktopLiveLayout(uiState.settings.desktopWebLayout)
    }


    // Ô nào bị nền tảng yêu cầu đăng nhập thì mở ngay màn hình đăng nhập của đúng nền tảng đó,
    // không để người dùng bấm nhầm vào trang mờ bên trong ô.
    val loginRequired = webStates.values.any { it.status == WebPageStatus.LOGIN_REQUIRED }
    LaunchedEffect(loginRequired) {
        if (loginRequired && !autoLoginOpened) {
            autoLoginOpened = true
            val index = webStates.entries
                .firstOrNull { it.key >= 0 && it.value.status == WebPageStatus.LOGIN_REQUIRED }
                ?.key
            val type = index?.let { slotIndex ->
                uiState.slots.firstOrNull { it.index == slotIndex }?.source?.type
            }
            if (index != null && type == SourceType.WEB) {
                // Trang web bất kỳ tự đăng nhập ngay trong WebView của ô (không có trang
                // đăng nhập chung); các nền tảng khác dùng màn hình đăng nhập dùng chung.
                webViewManager.openLogin(index)
            } else {
                loginType = type ?: SourceType.TIKTOK_WEB
            }
        } else if (!loginRequired) {
            autoLoginOpened = false
        }
    }

    val homeActions = remember(viewModel, webViewManager) {
        HomeActions(
            openSettings = viewModel::openSettings,
            openAddLive = viewModel::openAddLive,
            closeSlot = viewModel::closeSlot,
            reloadSlot = viewModel::reloadSlot,
            togglePause = viewModel::togglePause,
            toggleAudio = viewModel::toggleAudio,
            setVolume = viewModel::setVolume,
            expand = viewModel::expand,
            collapse = viewModel::collapse,
            closeAll = viewModel::closeAll,
            saveNow = viewModel::saveNow,
            webBack = { index -> webViewManager.goBack(index) },
            webLogin = { index ->
                // Đọc state mới nhất thay vì giá trị uiState lúc remember (tránh closure cũ);
                // tìm theo slot.index chứ không theo vị trí trong danh sách.
                val type = viewModel.uiState.value.slots
                    .firstOrNull { it.index == index }?.source?.type
                if (type == SourceType.WEB) {
                    webViewManager.openLogin(index)
                } else {
                    loginType = type ?: SourceType.TIKTOK_WEB
                }
            },
            toggleWebMute = webViewManager::toggleMute,
            toggleWebLayout = webViewManager::toggleSlotDesktopLayout,
            consumeMessage = viewModel::consumeMessage,
        )
    }

    val settingsActions = remember(viewModel) {
        SettingsActions(
            back = viewModel::closeSettings,
            setQuality = viewModel::setQualityPreset,
            setAutoReconnect = viewModel::setAutoReconnect,
            setAutoSave = viewModel::setAutoSave,
            setDataSaver = viewModel::setDataSaver,
            setSingleAudioOnly = viewModel::setSingleAudioOnly,
            setDesktopWebLayout = viewModel::setDesktopWebLayout,
            stopAllPlayers = viewModel::stopAllPlayers,
            closeAll = viewModel::closeAll,
            saveNow = viewModel::saveNow,
            refreshCapabilities = viewModel::refreshCapabilities,
            login = { type -> loginType = type },
        )
    }

    val addLiveActions = remember(viewModel) {
        AddLiveActions(
            setType = viewModel::setDraftType,
            setUrl = viewModel::setDraftUrl,
            setLabel = viewModel::setDraftLabel,
            setSlot = viewModel::setDraftSlot,
            connect = viewModel::connectDraft,
            dismiss = viewModel::dismissDraft,
        )
    }

    val activeLoginType = loginType
    if (activeLoginType != null) {
        // Thay hẳn nội dung thay vì phủ lên: không lộ lưới/overlay phía sau và
        // không để SurfaceView của player native đè lên màn hình đăng nhập.
        PlatformLoginDialog(
            manager = webViewManager,
            type = activeLoginType,
            onDismiss = {
                loginType = null
                webViewManager.closeLoginPopup()
            },
            onLoggedIn = {
                loginType = null
                webViewManager.closeLoginPopup()
                webViewManager.flushCookies()
                viewModel.closeSettings()
                reloadAfterLogin = true
            },
        )
    } else {
        when (uiState.screen) {
            AppScreen.HOME -> LiveQuadScreen(
                uiState = uiState,
                webStates = webStates,
                webViewManager = webViewManager,
                playerProvider = playerProvider,
                actions = homeActions,
                modifier = Modifier.fillMaxSize(),
            )

            AppScreen.SETTINGS -> SettingsScreen(
                uiState = uiState,
                actions = settingsActions,
                modifier = Modifier.fillMaxSize(),
            )
        }

        uiState.draft?.let { draft ->
            AddLiveDialog(
                draft = draft,
                occupiedSlots = uiState.slots.filter { it.source != null }.map { it.index }.toSet(),
                actions = addLiveActions,
            )
        }
    }

    // Đợi cookie/phiên đăng nhập ổn định rồi mới tải lại toàn bộ ô web (TikTok/YouTube/Facebook/trang khác).
    LaunchedEffect(reloadAfterLogin) {
        if (!reloadAfterLogin) return@LaunchedEffect
        delay(700)
        webViewManager.flushCookies()
        uiState.slots
            .filter { it.source?.type?.isWeb == true }
            .forEach { slot -> webViewManager.reload(slot.index) }
        reloadAfterLogin = false
    }

    val emptySlotSignature = uiState.slots.map { it.source == null }
    LaunchedEffect(emptySlotSignature) {
        uiState.slots.filter { it.source == null }.forEach { slot ->
            webViewManager.destroy(slot.index)
        }
    }

    DisposableEffect(webViewManager) {
        onDispose { webViewManager.destroyAll() }
    }
}
