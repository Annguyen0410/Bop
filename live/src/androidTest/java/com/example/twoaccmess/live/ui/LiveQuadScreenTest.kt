package com.example.twoaccmess.live.ui

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.twoaccmess.live.source.SourceType
import com.example.twoaccmess.live.source.StreamSource
import com.example.twoaccmess.live.ui.components.AddLiveActions
import com.example.twoaccmess.live.ui.components.AddLiveDialog
import com.example.twoaccmess.live.ui.home.HomeActions
import com.example.twoaccmess.live.ui.home.LiveQuadScreen
import com.example.twoaccmess.live.ui.theme.LiveQuadTheme
import com.example.twoaccmess.live.viewmodel.AddLiveDraft
import com.example.twoaccmess.live.viewmodel.LiveQuadUiState
import com.example.twoaccmess.live.viewmodel.SlotUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LiveQuadScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun emptyGridShowsFourAddLiveButtons() {
        composeRule.setContent {
            LiveQuadTheme {
                LiveQuadScreen(
                    uiState = LiveQuadUiState(isLoaded = true),
                    webStates = emptyMap(),
                    webViewManager = null,
                    playerProvider = { null },
                    actions = HomeActions(),
                )
            }
        }

        composeRule.onAllNodesWithText("Thêm live").assertCountEquals(4)
        composeRule.onNodeWithText("LiveQuad").assertIsDisplayed()
    }

    @Test
    fun settingsButtonInvokesCallback() {
        var opened = false
        composeRule.setContent {
            LiveQuadTheme {
                LiveQuadScreen(
                    uiState = LiveQuadUiState(isLoaded = true),
                    webStates = emptyMap(),
                    webViewManager = null,
                    playerProvider = { null },
                    actions = HomeActions(openSettings = { opened = true }),
                )
            }
        }

        composeRule.onNodeWithContentDescription("Cài đặt").performClick()
        composeRule.runOnIdle { assertTrue(opened) }
    }

    @Test
    fun expandButtonReportsSlotIndex() {
        var expandedIndex = -1
        val state = LiveQuadUiState(
            slots = List(4) { index ->
                if (index == 0) {
                    SlotUiState(
                        index = index,
                        source = StreamSource(
                            SourceType.TIKTOK_WEB,
                            "https://www.tiktok.com/@creator/live",
                            "@creator · LIVE",
                        ),
                    )
                } else {
                    SlotUiState(index)
                }
            },
            audibleSlots = emptySet(),
            isLoaded = true,
        )

        composeRule.setContent {
            LiveQuadTheme {
                LiveQuadScreen(
                    uiState = state,
                    webStates = emptyMap(),
                    webViewManager = null,
                    playerProvider = { null },
                    actions = HomeActions(expand = { expandedIndex = it }),
                )
            }
        }

        composeRule.onNodeWithContentDescription("Phóng to ô 1").performClick()
        composeRule.runOnIdle { assertEquals(0, expandedIndex) }
    }

    @Test
    fun zoomedLayoutOffersBackToGrid() {
        var collapsed = false
        val state = LiveQuadUiState(
            slots = List(4) { index ->
                if (index == 0) {
                    SlotUiState(
                        index = index,
                        source = StreamSource(
                            SourceType.HLS,
                            "https://cdn.example.com/live.m3u8",
                            "Test HLS",
                        ),
                    )
                } else {
                    SlotUiState(index)
                }
            },
            zoomedSlot = 0,
            isLoaded = true,
        )

        composeRule.setContent {
            LiveQuadTheme {
                LiveQuadScreen(
                    uiState = state,
                    webStates = emptyMap(),
                    webViewManager = null,
                    playerProvider = { null },
                    actions = HomeActions(collapse = { collapsed = true }),
                )
            }
        }

        composeRule.onNodeWithText("Quay lại 2×2").performClick()
        composeRule.runOnIdle { assertTrue(collapsed) }
    }

    @Test
    fun addLiveDialogShowsValidationError() {
        composeRule.setContent {
            LiveQuadTheme {
                AddLiveDialog(
                    draft = AddLiveDraft(
                        slotIndex = 1,
                        type = SourceType.HLS,
                        url = "https://cdn.example.com/video.mp4",
                        error = "Nguồn HLS cần URL kết thúc bằng .m3u8",
                    ),
                    occupiedSlots = emptySet(),
                    actions = AddLiveActions(),
                )
            }
        }

        composeRule.onNodeWithText("Thêm livestream").assertIsDisplayed()
        composeRule.onNodeWithText("Nguồn HLS cần URL kết thúc bằng .m3u8").assertIsDisplayed()
        composeRule.onNodeWithText("Kết nối").assertIsDisplayed()
    }
}
