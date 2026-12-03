package com.example.twoaccmess

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.hasTestTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The app spaces and the cache sweep, on a device — the half the JVM suite cannot reach.
 *
 * `AppSpacesTest` and `WebCacheSweepTest` pin the decisions (names, namespaces, the allow-list). These
 * tests drive the real hub and the real filesystem to catch what only a device has: that the settings
 * page actually creates a second space and offers the switch, that two spaces really hold separate
 * files, and that the sweep removes what is stale on this filesystem and keeps what is fresh and what it
 * does not own. Nothing here switches app space for real — that restarts the hub, which would take the
 * test process with it; the confirm dialog is inspected and cancelled instead.
 *
 * Run with a device or emulator: `./gradlew :app:connectedDebugAndroidTest`.
 */
@RunWith(AndroidJUnit4::class)
class AppSpacesE2ETest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private val created = mutableListOf<String>()

    @Before fun ready() {
        compose.waitUntil(10_000) { HubRepository.state.value.ready }
        if (!HubRepository.state.value.disclosureAccepted) {
            compose.onNodeWithText("I understand · continue").performClick()
            compose.waitForIdle()
        }
    }

    @After fun removeCreatedSpaces() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        created.forEach { AppSpaces.delete(context, it) }
    }

    @Test fun theSettingsPageCreatesASecondAppSpaceAndOffersTheSwitch() {
        compose.onNodeWithTag("nav-settings").performClick()
        compose.onNodeWithTag("page-list").performScrollToNode(hasTestTag("app-space-main")).assertExists()
        compose.onNodeWithTag("app-space-new").performTextInput("Work E2E")
        compose.onNodeWithTag("app-space-create").performClick()
        compose.waitUntil(5_000) {
            AppSpaces.list(compose.activity).any { it.name == "Work E2E" }
        }
        val space = AppSpaces.list(compose.activity).first { it.name == "Work E2E" }
        created += space.id
        assertNotEquals("a second app space is not the main profile",
            AppSpaces.dir(compose.activity, AppSpaces.MAIN), AppSpaces.dir(compose.activity, space.id))

        // The switch is offered for the other space and explains itself before it restarts anything.
        compose.onNodeWithTag("page-list").performScrollToNode(hasTestTag("app-space-switch-${space.id}"))
        compose.onNodeWithTag("app-space-switch-${space.id}").performClick()
        compose.onNodeWithText("nothing crosses between them", substring = true).assertIsDisplayed()
        compose.onNodeWithTag("app-space-switch-confirm").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
    }

    @Test fun twoAppSpacesHoldSeparateFilesOnTheRealFilesystem() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val work = AppSpaces.create(context, "Isolation E2E")
        assertNotNull("the registry accepts a new space", work)
        created += work!!.id
        try {
            File(AppSpaces.dir(context, AppSpaces.MAIN), "e2e-marker").writeText("main")
            File(AppSpaces.dir(context, work.id), "e2e-marker").writeText("work")
            assertEquals("main", File(AppSpaces.dir(context, AppSpaces.MAIN), "e2e-marker").readText())
            assertEquals("work", File(AppSpaces.dir(context, work.id), "e2e-marker").readText())
        } finally {
            File(AppSpaces.dir(context, AppSpaces.MAIN), "e2e-marker").delete()
            File(AppSpaces.dir(context, work.id), "e2e-marker").delete()
        }
    }

    @Test fun theCacheSweepRemovesWhatIsStaleAndKeepsWhatItDoesNotOwn() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val root = File(context.applicationInfo.dataDir, "app_webview_e2e")
        val cache = File(root, "Code Cache")
        val other = File(root, "Local Storage") // not on the allow-list: cookies and storage live nearby
        val stale = File(cache, "stale.js")
        val fresh = File(cache, "fresh.js")
        val untouched = File(other, "leveldb")
        cache.mkdirs(); other.mkdirs()
        stale.writeText("x".repeat(1024)); fresh.writeText("y".repeat(1024)); untouched.writeText("z".repeat(1024))
        stale.setLastModified(System.currentTimeMillis() - 30L * 24 * 60 * 60 * 1000) // 30 days old
        try {
            val result = WebCacheSweep.sweep(context)
            assertTrue("the stale file is freed (${result.freedBytes} bytes)", !stale.exists())
            assertTrue("a fresh file is kept", fresh.exists())
            assertTrue("a directory the sweep does not own is never touched", untouched.exists())
            assertTrue("and the sweep reports what it did", result.removedFiles >= 1 || result.sweptDirs >= 1)
        } finally {
            root.deleteRecursively()
        }
    }
}