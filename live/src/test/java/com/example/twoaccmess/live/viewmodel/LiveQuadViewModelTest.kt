package com.example.twoaccmess.live.viewmodel

import com.example.twoaccmess.live.data.AppSettings
import com.example.twoaccmess.live.data.LiveSlot
import com.example.twoaccmess.live.data.LiveSlotRepository
import com.example.twoaccmess.live.data.SettingsRepository
import com.example.twoaccmess.live.diagnostics.DeviceCapabilities
import com.example.twoaccmess.live.diagnostics.DeviceInfoProvider
import com.example.twoaccmess.live.diagnostics.LoadLevel
import com.example.twoaccmess.live.diagnostics.PlaybackDiagnostics
import com.example.twoaccmess.live.diagnostics.ResourceSignals
import com.example.twoaccmess.live.playback.NativePlaybackStatus
import com.example.twoaccmess.live.playback.NativeSlotState
import com.example.twoaccmess.live.playback.NetworkMonitor
import com.example.twoaccmess.live.playback.PlaybackEngine
import com.example.twoaccmess.live.source.SourceType
import com.example.twoaccmess.live.source.StreamRepository
import com.example.twoaccmess.live.source.StreamSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LiveQuadViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun restoresSavedSlotsAndAttachesNativePlayers() = runTest(dispatcher) {
        val harness = harness(
            slots = listOf(
                LiveSlot(0, StreamSource(SourceType.HLS, "https://a.example.com/live.m3u8", "A")),
                LiveSlot(1, StreamSource(SourceType.TIKTOK_WEB, "https://www.tiktok.com/@a/live", "TikTok")),
            ),
        )
        advanceUntilIdle()

        val state = harness.vm.uiState.value
        assertTrue(state.isLoaded)
        assertEquals(SourceType.HLS, state.slots[0].source?.type)
        assertEquals(setOf(0), harness.engine.attached.keys)
        assertEquals(setOf(0), harness.engine.audible)
        assertEquals(setOf(0), state.audibleSlots)
        assertEquals(LoadLevel.NORMAL, state.resourceDecision.level)
        assertNotNull(state.capabilities)
    }

    @Test
    fun invalidUrlKeepsDialogOpenWithMessage() = runTest(dispatcher) {
        val harness = harness()
        advanceUntilIdle()

        harness.vm.openAddLive(1)
        harness.vm.setDraftType(SourceType.HLS)
        harness.vm.setDraftUrl("https://cdn.example.com/video.mp4")
        harness.vm.connectDraft()

        val draft = harness.vm.uiState.value.draft
        assertNotNull(draft)
        assertTrue(draft?.error?.contains(".m3u8") == true)
        assertTrue(harness.engine.attached.isEmpty())
    }

    @Test
    fun validHlsUrlAttachesPlayerAndPersistsSlot() = runTest(dispatcher) {
        val harness = harness()
        advanceUntilIdle()

        harness.vm.openAddLive(2)
        harness.vm.setDraftType(SourceType.HLS)
        harness.vm.setDraftUrl("https://cdn.example.com/live/index.m3u8")
        harness.vm.connectDraft()
        advanceUntilIdle()

        assertEquals("https://cdn.example.com/live/index.m3u8", harness.engine.attached[2]?.url)
        assertNull(harness.vm.uiState.value.draft)
        assertEquals(setOf(2), harness.vm.uiState.value.audibleSlots)
        val saved = harness.slots.savedSlots
        assertNotNull(saved)
        assertEquals(SourceType.HLS, saved?.get(2)?.source?.type)
    }

    @Test
    fun tiktokSourceNeverCreatesNativePlayerAndCannotBeMuted() = runTest(dispatcher) {
        val harness = harness()
        advanceUntilIdle()

        harness.vm.openAddLive(0)
        harness.vm.setDraftType(SourceType.TIKTOK_WEB)
        harness.vm.setDraftUrl("https://www.tiktok.com/@creator/live")
        harness.vm.connectDraft()
        advanceUntilIdle()

        assertEquals(SourceType.TIKTOK_WEB, harness.vm.uiState.value.slots[0].source?.type)
        assertTrue(harness.engine.detachCalls.contains(0))
        assertTrue(harness.engine.attached.isEmpty())

        harness.vm.toggleAudio(0)
        assertTrue(harness.vm.uiState.value.message?.contains("WebView") == true)
        assertTrue(harness.engine.audible.isEmpty())

        harness.vm.togglePause(0)
        assertTrue(harness.vm.uiState.value.message?.contains("WebView") == true)
    }

    @Test
    fun nonTikTokWebSourcesNeverCreateNativePlayerAndCannotBeMuted() = runTest(dispatcher) {
        val harness = harness()
        advanceUntilIdle()
        val sources = listOf(
            SourceType.YOUTUBE_WEB to "https://www.youtube.com/@creator/live",
            SourceType.FACEBOOK_WEB to "https://www.facebook.com/creator/videos/12345",
            SourceType.WEB to "https://kick.com/creator",
        )

        sources.forEachIndexed { index, (type, url) ->
            harness.vm.openAddLive(index)
            harness.vm.setDraftType(type)
            harness.vm.setDraftUrl(url)
            harness.vm.connectDraft()
            advanceUntilIdle()

            assertEquals(type, harness.vm.uiState.value.slots[index].source?.type)
            assertTrue(harness.engine.detachCalls.contains(index))
            assertTrue(harness.engine.attached.isEmpty())

            harness.vm.toggleAudio(index)
            assertTrue(harness.vm.uiState.value.message?.contains("WebView") == true)
            assertTrue(harness.engine.audible.isEmpty())

            harness.vm.togglePause(index)
            assertTrue(harness.vm.uiState.value.message?.contains("WebView") == true)
        }
    }

    @Test
    fun savedWebSlotsRestoreWithoutAttachingNativePlayers() = runTest(dispatcher) {
        val harness = harness(
            slots = listOf(
                LiveSlot(0, StreamSource(SourceType.YOUTUBE_WEB, "https://www.youtube.com/@a/live", "YT")),
                LiveSlot(1, StreamSource(SourceType.TIKTOK_WEB, "https://www.tiktok.com/@a/live", "TikTok")),
                LiveSlot(2, StreamSource(SourceType.FACEBOOK_WEB, "https://www.facebook.com/a/videos/1", "FB")),
                LiveSlot(3, StreamSource(SourceType.WEB, "https://kick.com/a", "Kick")),
            ),
        )
        advanceUntilIdle()

        val state = harness.vm.uiState.value
        assertTrue(state.isLoaded)
        assertTrue(harness.engine.attached.isEmpty())
        assertTrue(harness.engine.detachCalls.isEmpty())
        assertTrue(state.audibleSlots.isEmpty())
        assertEquals(
            setOf(
                SourceType.YOUTUBE_WEB,
                SourceType.TIKTOK_WEB,
                SourceType.FACEBOOK_WEB,
                SourceType.WEB,
            ),
            state.slots.mapNotNull { it.source?.type }.toSet(),
        )
    }

    @Test
    fun reloadSlotOnWebSourcesBumpsReloadTokenInsteadOfRetryingNativePlayer() = runTest(dispatcher) {
        val harness = harness(
            slots = listOf(
                LiveSlot(0, StreamSource(SourceType.YOUTUBE_WEB, "https://www.youtube.com/@a/live", "YT")),
                LiveSlot(1, StreamSource(SourceType.FACEBOOK_WEB, "https://www.facebook.com/a/videos/1", "FB")),
                LiveSlot(2, StreamSource(SourceType.WEB, "https://kick.com/a", "Kick")),
                LiveSlot(3, StreamSource(SourceType.TIKTOK_WEB, "https://www.tiktok.com/@a/live", "TikTok")),
            ),
        )
        advanceUntilIdle()

        for (index in 0..3) {
            harness.vm.reloadSlot(index)
            harness.vm.reloadSlot(index)
        }
        advanceUntilIdle()

        assertEquals(setOf(0, 1, 2, 3), harness.vm.uiState.value.webReloadTokens.keys)
        assertTrue(harness.vm.uiState.value.webReloadTokens.values.all { it == 2 })
        assertTrue(harness.engine.retryCalls.isEmpty())
        assertTrue(harness.engine.attached.isEmpty())
    }

    @Test
    fun audioToggleKeepsOnlyOneAudibleSlotByDefault() = runTest(dispatcher) {
        val harness = harness(slots = fourNativeSlots())
        advanceUntilIdle()
        assertEquals(setOf(0), harness.engine.audible)

        harness.vm.toggleAudio(2)
        assertEquals(setOf(2), harness.engine.audible)
        assertEquals(setOf(2), harness.vm.uiState.value.audibleSlots)

        harness.vm.toggleAudio(2)
        assertTrue(harness.engine.audible.isEmpty())
    }

    @Test
    fun multipleAudioSlotsAllowedWhenSettingDisabled() = runTest(dispatcher) {
        val harness = harness(
            slots = fourNativeSlots(),
            settings = AppSettings(singleAudioOnly = false),
        )
        advanceUntilIdle()

        harness.vm.toggleAudio(1)
        harness.vm.toggleAudio(3)
        advanceUntilIdle()

        assertEquals(setOf(0, 1, 3), harness.engine.audible)
    }

    @Test
    fun closeSlotDetachesAndPersistsWhenAutoSaveEnabled() = runTest(dispatcher) {
        val harness = harness(slots = fourNativeSlots())
        advanceUntilIdle()

        harness.vm.closeSlot(1)
        advanceUntilIdle()

        assertTrue(harness.engine.detachCalls.contains(1))
        assertNull(harness.vm.uiState.value.slots[1].source)
        assertNotNull(harness.slots.savedSlots)
    }

    @Test
    fun autoSaveDisabledDoesNotWriteToStore() = runTest(dispatcher) {
        val harness = harness(
            slots = fourNativeSlots(),
            settings = AppSettings(autoSaveSlots = false),
        )
        advanceUntilIdle()

        harness.vm.closeSlot(0)
        advanceUntilIdle()

        assertNull(harness.slots.savedSlots)
    }

    @Test
    fun zoomAndCollapseChangeLayoutState() = runTest(dispatcher) {
        val harness = harness(slots = fourNativeSlots())
        advanceUntilIdle()

        harness.vm.expand(2)
        assertEquals(2, harness.vm.uiState.value.zoomedSlot)
        harness.vm.collapse()
        assertNull(harness.vm.uiState.value.zoomedSlot)

        harness.vm.expand(3)
        harness.vm.closeSlot(3)
        assertNull(harness.vm.uiState.value.zoomedSlot)
    }

    @Test
    fun closeAllClearsSourcesAndStopsPlayers() = runTest(dispatcher) {
        val harness = harness(slots = fourNativeSlots())
        advanceUntilIdle()

        harness.vm.closeAll()
        advanceUntilIdle()

        assertTrue(harness.engine.stoppedAll)
        assertTrue(harness.vm.uiState.value.slots.all { it.source == null })
        assertTrue(harness.vm.uiState.value.audibleSlots.isEmpty())
        assertEquals(4, harness.engine.detachCalls.size)
    }

    @Test
    fun criticalThermalPausesExtraStreamsAndNormalResumesThem() = runTest(dispatcher) {
        val harness = harness(slots = fourNativeSlots())
        advanceUntilIdle()

        harness.deviceInfo.signals = ResourceSignals(
            thermalStatus = 4,
            availableRamMb = 6_000,
            totalRamMb = 12_288,
            maxAvcInstances = 8,
        )
        harness.vm.refreshCapabilities()
        advanceUntilIdle()

        val state = harness.vm.uiState.value
        assertEquals(LoadLevel.CRITICAL, state.resourceDecision.level)
        assertEquals(1, state.resourceDecision.maxConcurrentNativePlayers)
        assertTrue(harness.engine.pauseCalls.isNotEmpty())
        assertTrue(state.slots.count { it.pausedByGovernor } >= 3)
        assertEquals(NativePlaybackStatus.PAUSED, harness.engine.status(1))

        harness.deviceInfo.signals = ResourceSignals(
            thermalStatus = 0,
            availableRamMb = 6_000,
            totalRamMb = 12_288,
            maxAvcInstances = 8,
        )
        harness.vm.refreshCapabilities()
        advanceUntilIdle()

        assertEquals(LoadLevel.NORMAL, harness.vm.uiState.value.resourceDecision.level)
        assertTrue(harness.engine.playCalls.isNotEmpty())
        assertTrue(harness.vm.uiState.value.slots.none { it.pausedByGovernor })
    }

    @Test
    fun networkRegainRetriesErroredNativeSlot() = runTest(dispatcher) {
        val harness = harness(slots = fourNativeSlots())
        advanceUntilIdle()

        harness.engine.setStatus(1, NativePlaybackStatus.ERROR)
        harness.network.mutableOnline.value = false
        advanceUntilIdle()
        harness.network.mutableOnline.value = true
        advanceUntilIdle()

        assertTrue(harness.engine.retryCalls.contains(1))
    }

    @Test
    fun hostLifecyclePausesAndResumesActiveSlots() = runTest(dispatcher) {
        val harness = harness(slots = fourNativeSlots())
        advanceUntilIdle()

        harness.vm.onHostStopped()
        assertEquals(NativePlaybackStatus.PAUSED, harness.engine.status(0))
        harness.vm.onHostStarted()
        assertEquals(NativePlaybackStatus.PLAYING, harness.engine.status(0))
    }

    @Test
    fun saveNowWritesCurrentSlots() = runTest(dispatcher) {
        val harness = harness(slots = fourNativeSlots())
        advanceUntilIdle()

        harness.vm.saveNow()
        advanceUntilIdle()

        assertEquals(4, harness.slots.savedSlots?.count { it.source != null })
        assertFalse(harness.vm.uiState.value.message.isNullOrEmpty())
    }

    // region Harness

    private class Harness(
        val vm: LiveQuadViewModel,
        val engine: FakeEngine,
        val slots: FakeLiveSlotRepository,
        val settings: FakeSettingsRepository,
        val deviceInfo: FakeDeviceInfo,
        val network: FakeNetworkMonitor,
    )

    private fun harness(
        slots: List<LiveSlot> = LiveSlot.emptyGrid(),
        settings: AppSettings = AppSettings(),
    ): Harness {
        val engine = FakeEngine()
        val slotRepository = FakeLiveSlotRepository(slots)
        val settingsRepository = FakeSettingsRepository(settings)
        val deviceInfo = FakeDeviceInfo()
        val network = FakeNetworkMonitor()
        val viewModel = LiveQuadViewModel(
            slotRepository = slotRepository,
            settingsRepository = settingsRepository,
            streamRepository = StreamRepository(),
            engine = engine,
            diagnostics = PlaybackDiagnostics(),
            deviceInfo = deviceInfo,
            networkMonitor = network,
            resourcePollIntervalMs = 0L,
        )
        return Harness(viewModel, engine, slotRepository, settingsRepository, deviceInfo, network)
    }

    private fun fourNativeSlots(): List<LiveSlot> = List(4) { index ->
        LiveSlot(
            index = index,
            source = StreamSource(
                type = if (index % 2 == 0) SourceType.HLS else SourceType.DASH,
                url = "https://cdn.example.com/live/$index" + if (index % 2 == 0) ".m3u8" else ".mpd",
                label = "Nguồn $index",
            ),
        )
    }

    private class FakeLiveSlotRepository(initial: List<LiveSlot>) : LiveSlotRepository {
        private val state = MutableStateFlow(initial)
        var savedSlots: List<LiveSlot>? = null
            private set

        override val slots: Flow<List<LiveSlot>> = state.map { LiveSlot.normalize(it) }

        override suspend fun save(slots: List<LiveSlot>) {
            savedSlots = slots
            state.value = slots
        }
    }

    private class FakeSettingsRepository(initial: AppSettings) : SettingsRepository {
        private val state = MutableStateFlow(initial)
        override val settings: Flow<AppSettings> = state

        override suspend fun set(settings: AppSettings) {
            state.value = settings
        }
    }

    private class FakeDeviceInfo : DeviceInfoProvider {
        var capabilities: DeviceCapabilities = DeviceCapabilities.UNKNOWN.copy(
            totalRamMb = 12_288,
            availableRamMb = 6_000,
            maxAvcInstances = 8,
            recommendedSlotCount = 4,
        )
        var signals: ResourceSignals = ResourceSignals(
            thermalStatus = 0,
            availableRamMb = 6_000,
            totalRamMb = 12_288,
            maxAvcInstances = 8,
        )

        override fun readCapabilities(): DeviceCapabilities = capabilities

        override fun readResourceSignals(maxAvcInstances: Int): ResourceSignals =
            signals.copy(maxAvcInstances = maxAvcInstances)
    }

    private class FakeNetworkMonitor(initial: Boolean = true) : NetworkMonitor {
        val mutableOnline = MutableStateFlow(initial)
        override val online: StateFlow<Boolean> = mutableOnline.asStateFlow()
    }

    private class FakeEngine : PlaybackEngine {
        val attached = LinkedHashMap<Int, StreamSource>()
        val detachCalls = mutableListOf<Int>()
        val pauseCalls = mutableListOf<Int>()
        val playCalls = mutableListOf<Int>()
        val retryCalls = mutableListOf<Int>()
        var audible: Set<Int> = emptySet()
            private set
        var stoppedAll = false
            private set
        var released = false
            private set

        private val _states = MutableStateFlow<Map<Int, NativeSlotState>>(emptyMap())
        override val states: StateFlow<Map<Int, NativeSlotState>> = _states

        override fun attach(index: Int, source: StreamSource, settings: AppSettings) {
            attached[index] = source
            setStatus(index, NativePlaybackStatus.PLAYING)
        }

        override fun detach(index: Int) {
            detachCalls += index
            attached.remove(index)
            _states.update { it - index }
            audible = audible - index
        }

        override fun play(index: Int) {
            playCalls += index
            setStatus(index, NativePlaybackStatus.PLAYING)
        }

        override fun pause(index: Int) {
            pauseCalls += index
            setStatus(index, NativePlaybackStatus.PAUSED)
        }

        override fun retry(index: Int) {
            retryCalls += index
            setStatus(index, NativePlaybackStatus.BUFFERING)
        }

        override fun setAudibleSlots(indices: Set<Int>) {
            audible = indices
        }

        override fun setVolume(index: Int, volume: Float) = Unit

        override fun stopAll() {
            stoppedAll = true
            _states.update { states ->
                states.mapValues { (_, state) -> state.copy(status = NativePlaybackStatus.STOPPED) }
            }
        }

        override fun updateSettings(settings: AppSettings) = Unit

        override fun release() {
            released = true
            attached.clear()
        }

        fun setStatus(index: Int, status: NativePlaybackStatus) {
            _states.update { it + (index to NativeSlotState(status = status)) }
        }

        fun status(index: Int): NativePlaybackStatus? = _states.value[index]?.status
    }

    // endregion

    @Test
    fun pastingUrlAutoDetectsPlatformUnlessUserPinnedType() = runTest(dispatcher) {
        val harness = harness()
        advanceUntilIdle()

        // Dán link YouTube khi chưa chọn tay → tự chuyển sang YouTube.
        harness.vm.openAddLive(0)
        harness.vm.setDraftUrl("https://www.youtube.com/@kenh/live")
        assertEquals(SourceType.YOUTUBE_WEB, harness.vm.uiState.value.draft?.type)

        // Người dùng đã chọn HLS rồi mới dán → giữ nguyên lựa chọn tay.
        harness.vm.setDraftType(SourceType.HLS)
        harness.vm.setDraftUrl("https://www.youtube.com/@kenh/live")
        assertEquals(SourceType.HLS, harness.vm.uiState.value.draft?.type)
        assertTrue(harness.vm.uiState.value.draft?.typePinned == true)
    }
}
