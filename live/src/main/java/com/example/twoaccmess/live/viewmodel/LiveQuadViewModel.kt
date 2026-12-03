package com.example.twoaccmess.live.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.media3.exoplayer.ExoPlayer
import com.example.twoaccmess.live.data.AppSettings
import com.example.twoaccmess.live.data.DataStoreLiveSlotRepository
import com.example.twoaccmess.live.data.DataStoreSettingsRepository
import com.example.twoaccmess.live.data.LiveSlot
import com.example.twoaccmess.live.data.LiveSlotRepository
import com.example.twoaccmess.live.data.QualityPreset
import com.example.twoaccmess.live.data.SettingsRepository
import com.example.twoaccmess.live.data.liveQuadPreferences
import com.example.twoaccmess.live.diagnostics.DeviceCapabilities
import com.example.twoaccmess.live.diagnostics.DeviceCapabilityChecker
import com.example.twoaccmess.live.diagnostics.DeviceInfoProvider
import com.example.twoaccmess.live.diagnostics.LoadLevel
import com.example.twoaccmess.live.diagnostics.PlaybackDiagnostics
import com.example.twoaccmess.live.diagnostics.ResourceDecision
import com.example.twoaccmess.live.diagnostics.ResourceGovernor
import com.example.twoaccmess.live.diagnostics.SlotDiagnostics
import com.example.twoaccmess.live.playback.AndroidNetworkMonitor
import com.example.twoaccmess.live.playback.AudioController
import com.example.twoaccmess.live.playback.NativePlaybackStatus
import com.example.twoaccmess.live.playback.NativeSlotState
import com.example.twoaccmess.live.playback.NetworkMonitor
import com.example.twoaccmess.live.playback.PlaybackEngine
import com.example.twoaccmess.live.playback.QuadPlayerManager
import com.example.twoaccmess.live.source.SourceBuildResult
import com.example.twoaccmess.live.source.SourceType
import com.example.twoaccmess.live.source.StreamValidator
import com.example.twoaccmess.live.source.StreamRepository
import com.example.twoaccmess.live.source.StreamSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class AppScreen {
    HOME,
    SETTINGS,
}

data class SlotUiState(
    val index: Int,
    val source: StreamSource? = null,
    val native: NativeSlotState = NativeSlotState(),
    val pausedByGovernor: Boolean = false,
) {
    val isNative: Boolean
        get() = source?.type?.isNative == true
}

data class AddLiveDraft(
    val slotIndex: Int,
    val type: SourceType = SourceType.TIKTOK_WEB,
    val url: String = "",
    val label: String = "",
    val error: String? = null,
    // Người dùng đã tự chọn loại nguồn: auto-detect theo URL phải nhường lựa chọn tay.
    val typePinned: Boolean = false,
)

data class LiveQuadUiState(
    val slots: List<SlotUiState> = List(LiveSlot.COUNT) { SlotUiState(it) },
    val zoomedSlot: Int? = null,
    val settings: AppSettings = AppSettings(),
    val capabilities: DeviceCapabilities? = null,
    val resourceDecision: ResourceDecision = ResourceDecision(),
    val diagnostics: Map<Int, SlotDiagnostics> = emptyMap(),
    val draft: AddLiveDraft? = null,
    val message: String? = null,
    val audibleSlots: Set<Int> = emptySet(),
    val webReloadTokens: Map<Int, Int> = emptyMap(),
    val screen: AppScreen = AppScreen.HOME,
    val isLoaded: Boolean = false,
) {
    val zoomedSlotState: SlotUiState?
        get() = zoomedSlot?.let { index -> slots.firstOrNull { it.index == index } }

    val occupiedCount: Int
        get() = slots.count { it.source != null }
}

/**
 * ViewModel duy nhất của LiveQuad. Không giữ Activity/Context: player và DataStore
 * được inject qua factory với application context.
 */
class LiveQuadViewModel(
    private val slotRepository: LiveSlotRepository,
    private val settingsRepository: SettingsRepository,
    private val streamRepository: StreamRepository,
    private val engine: PlaybackEngine,
    private val diagnostics: PlaybackDiagnostics,
    private val deviceInfo: DeviceInfoProvider,
    private val networkMonitor: NetworkMonitor,
    private val audioController: AudioController = AudioController(),
    private val resourceGovernor: ResourceGovernor = ResourceGovernor(),
    private val resourcePollIntervalMs: Long = 20_000L,
    private val onDispose: () -> Unit = {},
) : ViewModel() {

    private val _uiState = MutableStateFlow(LiveQuadUiState())
    val uiState: StateFlow<LiveQuadUiState> = _uiState.asStateFlow()

    private val governorPaused = mutableSetOf<Int>()
    private val hostPaused = mutableSetOf<Int>()
    private var hostInBackground = false
    private var wasOnline = networkMonitor.online.value

    init {
        observeSettings()
        observeEngineStates()
        observeDiagnostics()
        observeNetwork()
        bootstrap()
        startResourceLoop()
    }

    // region Public API

    fun openSettings() {
        refreshCapabilities()
        _uiState.value = _uiState.value.copy(screen = AppScreen.SETTINGS)
    }

    fun closeSettings() {
        _uiState.value = _uiState.value.copy(screen = AppScreen.HOME)
    }

    fun openAddLive(slotIndex: Int? = null) {
        val target = slotIndex
            ?.coerceIn(0, LiveSlot.COUNT - 1)
            ?: _uiState.value.slots.firstOrNull { it.source == null }?.index
            ?: 0
        _uiState.value = _uiState.value.copy(
            draft = AddLiveDraft(slotIndex = target),
            screen = AppScreen.HOME,
            zoomedSlot = null,
        )
    }

    fun dismissDraft() {
        _uiState.value = _uiState.value.copy(draft = null)
    }

    fun setDraftType(type: SourceType) {
        updateDraft { it.copy(type = type, error = null, typePinned = true) }
    }

    fun setDraftUrl(url: String) {
        // Dán link → tự nhận diện nền tảng (TikTok/YouTube/Facebook/HLS/DASH) và chọn đúng
        // loại nguồn; người dùng bấm chip để đổi tay thì lựa chọn tay được giữ nguyên.
        updateDraft {
            val detected = if (it.typePinned) null else StreamValidator().detect(url)
            it.copy(url = url, error = null, type = detected ?: it.type)
        }
    }

    fun setDraftLabel(label: String) {
        updateDraft { it.copy(label = label) }
    }

    fun setDraftSlot(index: Int) {
        if (index !in 0 until LiveSlot.COUNT) return
        updateDraft { it.copy(slotIndex = index) }
    }

    fun connectDraft() {
        val draft = _uiState.value.draft ?: return
        if (draft.url.isBlank()) {
            updateDraft { it.copy(error = "Nhập URL livestream trước khi kết nối.") }
            return
        }
        when (val result = streamRepository.build(draft.type, draft.url, draft.label)) {
            is SourceBuildResult.Rejected -> updateDraft { it.copy(error = result.message) }
            is SourceBuildResult.Ready -> applySource(draft.slotIndex, result.source)
        }
    }

    fun closeSlot(index: Int) {
        engine.detach(index)
        governorPaused.remove(index)
        hostPaused.remove(index)
        _uiState.value = _uiState.value.copy(
            slots = _uiState.value.slots.map { slot ->
                if (slot.index == index) SlotUiState(index) else slot
            },
            zoomedSlot = if (_uiState.value.zoomedSlot == index) null else _uiState.value.zoomedSlot,
            audibleSlots = _uiState.value.audibleSlots - index,
            webReloadTokens = _uiState.value.webReloadTokens - index,
            message = "Đã đóng ô ${index + 1}",
        )
        engine.setAudibleSlots(_uiState.value.audibleSlots)
        persistIfAutoSave()
    }

    fun reloadSlot(index: Int) {
        val slot = _uiState.value.slots.firstOrNull { it.index == index } ?: return
        val source = slot.source ?: return
        governorPaused.remove(index)
        if (source.type.isNative) {
            engine.retry(index)
        } else {
            val token = (_uiState.value.webReloadTokens[index] ?: 0) + 1
            _uiState.value = _uiState.value.copy(
                webReloadTokens = _uiState.value.webReloadTokens + (index to token),
            )
        }
    }

    fun togglePause(index: Int) {
        val slot = _uiState.value.slots.firstOrNull { it.index == index } ?: return
        if (slot.source == null) return
        if (!slot.isNative) {
            _uiState.value = _uiState.value.copy(
                message = "WebView không có API tạm dừng chính thức. Dùng Tải lại để làm mới trang TikTok.",
            )
            return
        }
        governorPaused.remove(index)
        if (slot.native.isActive) {
            engine.pause(index)
        } else {
            engine.play(index)
        }
    }

    fun toggleAudio(index: Int) {
        val slot = _uiState.value.slots.firstOrNull { it.index == index } ?: return
        if (slot.source == null) return
        if (!slot.isNative) {
            _uiState.value = _uiState.value.copy(
                message = "Dùng nút loa trên ô TikTok để tắt/bật tiếng riêng của WebView đó.",
            )
            return
        }
        val next = audioController.toggle(
            current = _uiState.value.audibleSlots,
            index = index,
            singleAudioOnly = _uiState.value.settings.singleAudioOnly,
        )
        _uiState.value = _uiState.value.copy(audibleSlots = next)
        engine.setAudibleSlots(next)
    }

    fun setVolume(index: Int, volume: Float) {
        engine.setVolume(index, volume)
    }

    fun expand(index: Int) {
        val slot = _uiState.value.slots.firstOrNull { it.index == index } ?: return
        if (slot.source == null) return
        _uiState.value = _uiState.value.copy(zoomedSlot = index)
    }

    fun collapse() {
        _uiState.value = _uiState.value.copy(zoomedSlot = null)
    }

    fun closeAll() {
        _uiState.value.slots.forEach { engine.detach(it.index) }
        engine.stopAll()
        governorPaused.clear()
        hostPaused.clear()
        _uiState.value = _uiState.value.copy(
            slots = List(LiveSlot.COUNT) { SlotUiState(it) },
            zoomedSlot = null,
            audibleSlots = emptySet(),
            webReloadTokens = emptyMap(),
            draft = null,
            message = "Đã đóng toàn bộ livestream",
        )
        persistIfAutoSave()
    }

    fun stopAllPlayers() {
        engine.stopAll()
        governorPaused.clear()
        _uiState.value = _uiState.value.copy(message = "Đã dừng toàn bộ player native")
    }

    fun saveNow() {
        viewModelScope.launch {
            slotRepository.save(_uiState.value.slots.map { LiveSlot(it.index, it.source) })
            _uiState.value = _uiState.value.copy(message = "Đã lưu danh sách livestream")
        }
    }

    fun consumeMessage() {
        if (_uiState.value.message != null) {
            _uiState.value = _uiState.value.copy(message = null)
        }
    }

    fun refreshCapabilities() {
        val capabilities = deviceInfo.readCapabilities()
        _uiState.value = _uiState.value.copy(capabilities = capabilities)
        refreshResourceDecision()
    }

    fun setQualityPreset(preset: QualityPreset) = updateSettings { it.copy(qualityPreset = preset) }

    fun setAutoReconnect(enabled: Boolean) = updateSettings { it.copy(autoReconnect = enabled) }

    fun setAutoSave(enabled: Boolean) = updateSettings { it.copy(autoSaveSlots = enabled) }

    fun setDataSaver(enabled: Boolean) = updateSettings { it.copy(dataSaverMode = enabled) }

    fun setSingleAudioOnly(enabled: Boolean) = updateSettings { it.copy(singleAudioOnly = enabled) }

    fun setDesktopWebLayout(enabled: Boolean) =
        updateSettings { it.copy(desktopWebLayout = enabled) }

    fun onHostStopped() {
        hostInBackground = true
        hostPaused.clear()
        engine.states.value.filterValues { it.isActive }.keys.forEach { index ->
            hostPaused += index
            engine.pause(index)
        }
    }

    fun onHostStarted() {
        hostInBackground = false
        hostPaused.filterNot { governorPaused.contains(it) }.forEach { engine.play(it) }
        hostPaused.clear()
    }

    fun exoPlayerAt(index: Int): ExoPlayer? = (engine as? QuadPlayerManager)?.playerAt(index)

    override fun onCleared() {
        engine.release()
        onDispose()
        super.onCleared()
    }

    // endregion

    private fun bootstrap() {
        viewModelScope.launch {
            val settings = settingsRepository.settings.first()
            val savedSlots = LiveSlot.normalize(slotRepository.slots.first())
            val initialSlots = savedSlots.map { SlotUiState(it.index, it.source) }
            val firstNative = initialSlots.firstOrNull { it.isNative }?.index
            val audible = firstNative?.let { setOf(it) } ?: emptySet()
            _uiState.value = _uiState.value.copy(
                settings = settings,
                slots = initialSlots,
                audibleSlots = audible,
                isLoaded = true,
            )
            engine.updateSettings(effectiveSettings())
            initialSlots.forEach { slot ->
                val source = slot.source
                if (source != null && source.type.isNative) {
                    engine.attach(slot.index, source, effectiveSettings())
                }
            }
            engine.setAudibleSlots(audible)
            refreshCapabilities()
        }
    }

    private fun observeSettings() {
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                val previous = _uiState.value.settings
                _uiState.value = _uiState.value.copy(settings = settings)
                val playbackConfigChanged = previous.effectivePreset() != settings.effectivePreset() ||
                    previous.autoReconnect != settings.autoReconnect ||
                    previous.reconnectMaxAttempts != settings.reconnectMaxAttempts ||
                    previous.dataSaverMode != settings.dataSaverMode
                if (playbackConfigChanged) {
                    engine.updateSettings(effectiveSettings(settings))
                }
                if (previous.singleAudioOnly != settings.singleAudioOnly) {
                    normalizeAudible()
                }
                refreshResourceDecision()
            }
        }
    }

    private fun observeEngineStates() {
        viewModelScope.launch {
            engine.states.collect { states ->
                _uiState.value = _uiState.value.copy(
                    slots = _uiState.value.slots.map { slot ->
                        if (!slot.isNative) {
                            slot
                        } else {
                            slot.copy(native = states[slot.index] ?: NativeSlotState())
                        }
                    },
                )
            }
        }
    }

    private fun observeDiagnostics() {
        viewModelScope.launch {
            diagnostics.slots.collect { slots ->
                _uiState.value = _uiState.value.copy(diagnostics = slots)
            }
        }
    }

    private fun observeNetwork() {
        viewModelScope.launch {
            networkMonitor.online.collect { online ->
                val regained = online && !wasOnline
                wasOnline = online
                if (!regained || !_uiState.value.settings.autoReconnect) return@collect
                _uiState.value.slots
                    .filter { it.isNative && it.native.status == NativePlaybackStatus.ERROR }
                    .forEach { engine.retry(it.index) }
            }
        }
    }

    private fun startResourceLoop() {
        if (resourcePollIntervalMs <= 0L) return
        viewModelScope.launch {
            while (isActive) {
                delay(resourcePollIntervalMs)
                if (!hostInBackground) refreshResourceDecision()
            }
        }
    }

    private fun refreshResourceDecision() {
        val maxAvcInstances = _uiState.value.capabilities?.maxAvcInstances ?: 0
        val decision = resourceGovernor.evaluate(deviceInfo.readResourceSignals(maxAvcInstances))
        _uiState.value = _uiState.value.copy(resourceDecision = decision)

        if (decision.level == LoadLevel.NORMAL && governorPaused.isNotEmpty() && !hostInBackground) {
            governorPaused.toList().forEach { index ->
                if (_uiState.value.slots.any { it.index == index && it.isNative }) {
                    engine.play(index)
                }
            }
            governorPaused.clear()
            updateGovernorFlags()
        }

        // Áp preset bị giới hạn (ví dụ 360p khi thiết bị nóng) cho các player hiện có.
        engine.updateSettings(effectiveSettings())

        enforceConcurrency(decision)
    }

    private fun enforceConcurrency(decision: ResourceDecision) {
        val allowed = decision.maxConcurrentNativePlayers.coerceAtLeast(1)
        val active = _uiState.value.slots
            .filter { slot ->
                slot.isNative && (slot.native.isActive || slot.native.status == NativePlaybackStatus.RETRYING)
            }
            .map { it.index }
        if (active.size <= allowed) {
            updateGovernorFlags()
            return
        }
        val audible = _uiState.value.audibleSlots
        val keep = active.sortedBy { if (audible.contains(it)) 0 else 1 }.take(allowed).toSet()
        active.filterNot { keep.contains(it) }.forEach { index ->
            governorPaused += index
            engine.pause(index)
        }
        updateGovernorFlags()
    }

    private fun updateGovernorFlags() {
        _uiState.value = _uiState.value.copy(
            slots = _uiState.value.slots.map { slot ->
                slot.copy(pausedByGovernor = governorPaused.contains(slot.index))
            },
        )
    }

    private fun applySource(index: Int, source: StreamSource) {
        val currentAudible = _uiState.value.audibleSlots
        val nextAudible = when {
            !source.type.isNative -> currentAudible - index
            currentAudible.isEmpty() -> setOf(index)
            else -> currentAudible
        }
        _uiState.value = _uiState.value.copy(
            slots = _uiState.value.slots.map { slot ->
                if (slot.index == index) {
                    slot.copy(source = source, native = NativeSlotState(), pausedByGovernor = false)
                } else {
                    slot
                }
            },
            draft = null,
            audibleSlots = nextAudible,
            message = "Đã thêm: ${source.label}",
        )
        governorPaused.remove(index)
        hostPaused.remove(index)

        if (source.type.isNative) {
            engine.attach(index, source, effectiveSettings())
        } else {
            engine.detach(index)
        }
        engine.setAudibleSlots(_uiState.value.audibleSlots)
        persistIfAutoSave()
    }

    private fun normalizeAudible() {
        val available = _uiState.value.slots.filter { it.isNative }.map { it.index }.toSet()
        val normalized = audioController.normalize(
            current = _uiState.value.audibleSlots,
            singleAudioOnly = _uiState.value.settings.singleAudioOnly,
            available = available,
        )
        if (normalized != _uiState.value.audibleSlots) {
            _uiState.value = _uiState.value.copy(audibleSlots = normalized)
            engine.setAudibleSlots(normalized)
        }
    }

    private fun effectiveSettings(settings: AppSettings = _uiState.value.settings): AppSettings {
        val cap = _uiState.value.resourceDecision.qualityCap ?: return settings
        val preset = settings.effectivePreset()
        val cappedPreset = when {
            preset.maxHeightPx == null -> cap
            cap.maxHeightPx != null && preset.maxHeightPx > cap.maxHeightPx -> cap
            else -> preset
        }
        return settings.copy(qualityPreset = cappedPreset)
    }

    private fun updateDraft(transform: (AddLiveDraft) -> AddLiveDraft) {
        val draft = _uiState.value.draft ?: return
        _uiState.value = _uiState.value.copy(draft = transform(draft))
    }

    private fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            settingsRepository.set(transform(_uiState.value.settings))
        }
    }

    private fun persistIfAutoSave() {
        if (!_uiState.value.settings.autoSaveSlots) return
        val slots = _uiState.value.slots.map { LiveSlot(it.index, it.source) }
        viewModelScope.launch { slotRepository.save(slots) }
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val app = context.applicationContext
            val checker = DeviceCapabilityChecker(app)
            val diagnostics = PlaybackDiagnostics()
            val engine = QuadPlayerManager(app, diagnostics = diagnostics)
            val networkMonitor = AndroidNetworkMonitor(app)
            val viewModel = LiveQuadViewModel(
                slotRepository = DataStoreLiveSlotRepository(app.liveQuadPreferences),
                settingsRepository = DataStoreSettingsRepository(app.liveQuadPreferences),
                streamRepository = StreamRepository(),
                engine = engine,
                diagnostics = diagnostics,
                deviceInfo = checker,
                networkMonitor = networkMonitor,
                onDispose = { networkMonitor.close() },
            )
            return viewModel as T
        }
    }

}
