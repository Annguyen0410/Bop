package com.example.twoaccmess

import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** The pure policy of the engine-cache sweep. The filesystem half needs a device. */
class WebCacheSweepTest {
    private val day = 24 * 60 * 60 * 1000L
    private fun entry(name: String, size: Long, ageDays: Double) =
        WebCacheSweep.Entry(File(name), size, System.currentTimeMillis() - (ageDays * day).toLong())

    @Test fun ageIsTheFirstBoundWhateverTheSize() {
        val now = System.currentTimeMillis()
        val doomed = WebCacheSweep.plan(
            listOf(entry("old", 10, 20.0), entry("new", 10_000, 1.0)),
            now, 14 * day, 100 * 1024 * 1024)
        assertEquals(listOf("old"), doomed.map { it.file.name })
    }

    @Test fun sizeIsTheSecondBoundAndTheNewestBytesSurvive() {
        val now = System.currentTimeMillis()
        val doomed = WebCacheSweep.plan(
            listOf(entry("oldest", 40, 5.0), entry("middle", 40, 3.0), entry("newest", 40, 1.0)),
            now, 14 * day, 60)
        assertEquals(setOf("middle", "oldest"), doomed.map { it.file.name }.toSet())
    }

    @Test fun aFreshDirectoryWithinBudgetIsLeftExactlyAsItIs() {
        val now = System.currentTimeMillis()
        val files = listOf(entry("a", 10, 2.0), entry("b", 10, 3.0))
        assertEquals(emptyList<WebCacheSweep.Entry>(), WebCacheSweep.plan(files, now, 14 * day, 1024))
    }

    @Test fun theQuitPurgeDropsEvenFreshBytesZeroDaysAndZeroBudget() {
        val now = System.currentTimeMillis()
        // This is what WebCacheSweep.purge asks for at hub exit: no age protects a file and no budget
        // survives — "nothing is kept after Bop closes" in policy form.
        val doomed = WebCacheSweep.plan(listOf(entry("fresh", 4096, 0.01), entry("newer", 2048, 0.001)), now, 0, 0)
        assertEquals(setOf("fresh", "newer"), doomed.map { it.file.name }.toSet())
    }

    @Test fun theCandidatesAreRecreatableCachesAndNothingElse() {
        // Cookies, local storage, IndexedDB, Service Worker storage and Bop's own files are not on
        // this list, and a directory that is not named in it is never walked into.
        assertTrue(WebCacheSweep.CACHE_DIRS.contains("Code Cache"))
        assertTrue(WebCacheSweep.CACHE_DIRS.contains("Cache"))
        for (name in listOf("Cookies", "Local Storage", "IndexedDB", "Service Worker", "Session Storage", "WebStorage", "Network")) {
            assertFalse("$name must never be a sweep candidate", WebCacheSweep.CACHE_DIRS.contains(name))
        }
    }
}