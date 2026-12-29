package com.example.twoaccmess

import org.junit.Assert.*
import org.junit.Test

/**
 * The pure rules of the parallel app spaces: names, ids, namespaces and the registry codec. The file
 * and process side of [AppSpaces] needs a device and is covered by the instrumented tests.
 */
class AppSpacesTest {
    @Test fun mainIsTheProfileThisAppAlwaysHadAndNeverMoves() {
        assertEquals("", AppSpaces.namespace(AppSpaces.MAIN))
        // Every storage name of Main keeps its historical spelling, which is what keeps an upgrade
        // signed in: the settings file, the slot suffixes and the session index are all name-based.
        assertEquals("messenger_a", WebSessionPolicy.dataSuffix(AccountId.A))
        assertEquals("messenger_a", WebSessionPolicy.dataSuffix(AccountId.A, AppSpaces.MAIN))
        assertEquals("web-space-A", "web-space-${AppSpaces.namespace(AppSpaces.MAIN)}${AccountId.A.name}")
    }

    @Test fun everyOtherAppSpacePrefixesItsOwnNamespaceOntoEachStorageName() {
        assertEquals("work_", AppSpaces.namespace("work"))
        assertEquals("work_messenger_a", WebSessionPolicy.dataSuffix(AccountId.A, "work"))
        assertEquals("side_2_messenger_q", WebSessionPolicy.dataSuffix(AccountId(16), "side-2"))
        // The prefix is a legal WebView storage suffix in every case: letters, digits and underscores.
        for (id in listOf("work", "side-2", "x9", "a".repeat(AppSpaces.ID_MAX))) {
            val suffix = WebSessionPolicy.dataSuffix(AccountId.A, id)
            assertTrue("$suffix must be a legal storage name", suffix.matches(Regex("^[a-z0-9_]+$")))
        }
    }

    @Test fun namesAreCleanedBoundedAndNeverBlank() {
        assertEquals("Work things", AppSpaces.cleanName("  Work   things "))
        assertEquals(AppSpaces.NAME_MAX, AppSpaces.cleanName("x".repeat(999))?.length)
        assertNull(AppSpaces.cleanName(""))
        assertNull(AppSpaces.cleanName("   "))
        assertNull(AppSpaces.cleanName(null))
    }

    @Test fun idsAreDirectorySafeAndNamesWithoutUsableLettersStillGetOne() {
        assertTrue(AppSpaces.isValidId("work-2"))
        assertFalse(AppSpaces.isValidId("Work"))
        assertFalse(AppSpaces.isValidId("-work"))
        assertFalse(AppSpaces.isValidId(""))
        assertFalse(AppSpaces.isValidId("x".repeat(AppSpaces.ID_MAX + 1)))
        assertEquals("work-things", AppSpaces.slugFor("Work/things"))
        assertEquals("space", AppSpaces.slugFor("\uD83C\uDF38"))
    }

    @Test fun aCollidingLongSlugStillGetsANewBoundedId() {
        val base = AppSpaces.slugFor("WorkDepartmentEngineering")
        assertEquals(AppSpaces.ID_MAX, base.length)
        val second = AppSpaces.uniqueId("WorkDepartmentEngineering2", setOf(base))
        assertTrue(second != base)
        assertTrue(AppSpaces.isValidId(second))
        assertTrue(second.length <= AppSpaces.ID_MAX)
        // Even with several suffixes taken the loop still terminates and stays unique.
        val third = AppSpaces.uniqueId("WorkDepartmentEngineering2", setOf(base, second))
        assertTrue(third != base && third != second)
        assertTrue(AppSpaces.isValidId(third))
        assertTrue(third.length <= AppSpaces.ID_MAX)
    }

    @Test fun aRegistryThatIsMissingOrBrokenAlwaysYieldsMain() {
        assertEquals(listOf(AppSpaces.MAIN), AppSpaces.parseRegistry(null).map { it.id })
        assertEquals(listOf(AppSpaces.MAIN), AppSpaces.parseRegistry("{not json").map { it.id })
        assertEquals(listOf(AppSpaces.MAIN), AppSpaces.parseRegistry("[{\"id\":\"MAIN\",\"name\":\"\"}]").map { it.id })
        assertEquals(listOf(AppSpaces.MAIN), AppSpaces.parseRegistry("[]").map { it.id })
    }

    @Test fun aRegistryRoundTripsAndKeepsDuplicateIdsOut() {
        val spaces = listOf(AppSpaces.AppSpace(AppSpaces.MAIN, "Main", 0), AppSpaces.AppSpace("work", "Work", 7))
        val parsed = AppSpaces.parseRegistry(AppSpaces.encodeRegistry(spaces))
        assertEquals(spaces, parsed)
        // A hand-edited file with the same id twice keeps the first entry and never the second.
        assertEquals(listOf("main", "work"), AppSpaces.parseRegistry(
            """[{"id":"main","name":"Main"},{"id":"work","name":"Work"},{"id":"work","name":"Twin"}]"""
        ).map { it.id })
    }

    @Test fun onlyWebSlotProcessesBelongToAnAppSpace() {
        assertTrue(AppSpaces.isWebSlotProcess("com.example.twoaccmess:messenger_a"))
        assertFalse(AppSpaces.isWebSlotProcess("com.example.twoaccmess"))
        assertFalse(AppSpaces.isWebSlotProcess("com.example.twoaccmess:notaslot"))
    }
}