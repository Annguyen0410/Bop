package com.example.twoaccmess

import android.content.Context
import java.io.File

/**
 * The disposable engine caches of every web slot, and the bounds that keep them off the disk.
 *
 * The desktop round measured what Chromium writes for itself in one real profile: 1 153 MB, of which
 * the V8 code cache — the compiled bytecode of the pages' own JavaScript — was 1 088 MB, while the
 * HTTP cache held 552 KB. Android's WebView is the same engine with the same habits, one data
 * directory per slot (`app_webview_messenger_a`, `app_webview_messenger_b`, …), and nothing in the app
 * could reach those bytes before this.
 *
 * Every candidate here is a re-creatable accelerator. What is **never** a candidate and never walked:
 * cookies, local storage, IndexedDB, Service Worker storage, the saved logins, and anything Bop
 * writes. The allow-list below is the whole policy; a directory that is not named in it is left alone
 * even if it looks like a cache, because guessing at engine layouts is how a sweep eats a profile.
 *
 * Two bounds per cache directory, least-recently-used first — the same policy the desktop applies in
 * `desktop/src/main/engine-caches.js`:
 *
 * 1. **Age** — a file untouched for [STALE_DAYS] belongs to a page version long since replaced.
 * 2. **Size** — a directory over [DIR_BUDGET_MB] keeps its newest bytes and drops the rest.
 *
 * Only files are removed, never directories, and a file the engine currently holds is skipped
 * silently: the next sweep gets it. The worst a sweep costs is a page compiling its scripts again the
 * next time that page is opened.
 */
object WebCacheSweep {
    /** The only directories this sweep may ever touch. Matched by exact name at any depth. */
    val CACHE_DIRS = listOf(
        "Code Cache", // V8's compiled script cache — the measured megabytes
        "GPUCache",
        "GPUPersistentCache",
        "GrShaderCache",
        "ShaderCache",
        "DawnGraphiteCache",
        "DawnWebGPUCache",
        "DawnWebGPUPersistentCache",
        "blob_storage",
        // Unlike the desktop — where the HTTP cache has its own budget through Electron's cache API —
        // WebView offers no measurement API to the hub, so the same age/size bounds govern it here.
        "Cache",
    )
    const val STALE_DAYS = 14
    const val DIR_BUDGET_MB = 64L
    private const val MAX_DEPTH = 8

    /** One file in a cache directory: its name is only used for reporting. */
    data class Entry(val file: File, val size: Long, val mtime: Long)

    /** What one directory's sweep removes: stale first, then the oldest bytes past the budget. */
    fun plan(entries: List<Entry>, now: Long, staleMs: Long, budgetBytes: Long): List<Entry> {
        val stale = entries.filter { now - it.mtime >= staleMs }
        val fresh = entries.filter { now - it.mtime < staleMs }.sortedByDescending { it.mtime }
        val doomed = stale.toMutableList()
        var kept = fresh.sumOf { it.size }
        for (entry in fresh.asReversed()) { // oldest first over budget
            if (kept <= budgetBytes) break
            doomed += entry
            kept -= entry.size
        }
        return doomed
    }

    /**
     * Sweeps every web slot's engine caches under the app's data directory. Never throws: a sweep that
     * fails halfway has still handed back whatever it removed before that.
     *
     * The bounds are parameters so the quit purge ([purge]) can ask for zero of both.
     */
    fun sweep(
        context: Context,
        now: Long = System.currentTimeMillis(),
        staleDays: Int = STALE_DAYS,
        dirBudgetMb: Long = DIR_BUDGET_MB,
    ): Result {
        val staleMs = staleDays * 24 * 60 * 60 * 1000L
        val budgetBytes = dirBudgetMb * 1024 * 1024
        val result = Result(at = now)
        for (root in webViewRoots(context)) walk(root, 0, result) { dir ->
            val entries = dir.listFiles()?.mapNotNull { file ->
                if (!file.isFile) return@mapNotNull null
                try { Entry(file, file.length(), file.lastModified()) } catch (_: Throwable) { null }
            }.orEmpty()
            for (entry in plan(entries, now, staleMs, budgetBytes)) {
                try {
                    val size = entry.size
                    if (entry.file.delete()) { result.freedBytes += size; result.removedFiles += 1 }
                    else result.skippedFiles += 1
                } catch (_: Throwable) {
                    result.skippedFiles += 1
                }
            }
        }
        return result
    }

    data class Result(
        val at: Long,
        var freedBytes: Long = 0,
        var removedFiles: Int = 0,
        var sweptDirs: Int = 0,
        var skippedFiles: Int = 0,
    )

    /**
     * The quit purge: zero days and zero budget, so no age protects a file and no budget survives. This
     * is the Android half of "nothing is kept after Bop closes" — the desktop's `purgeDisposableCaches`
     * does the same for its profiles. A file the engine still holds is skipped exactly as in a sweep.
     */
    fun purge(context: Context, now: Long = System.currentTimeMillis()): Result =
        sweep(context, now = now, staleDays = 0, dirBudgetMb = 0)

    /** The engine's own storage trees: `app_webview`, `app_webview_messenger_a`, `app_chrome_…`. */
    private fun webViewRoots(context: Context): List<File> =
        File(context.applicationInfo.dataDir).listFiles()
            ?.filter { it.isDirectory && (it.name.startsWith("app_webview") || it.name.startsWith("app_chrome")) }
            .orEmpty()

    /** Walks one engine tree and hands every allow-listed cache directory to [onCacheDir]. */
    private fun walk(dir: File, depth: Int, result: Result, onCacheDir: (File) -> Unit) {
        if (depth > MAX_DEPTH) return
        if (CACHE_DIRS.contains(dir.name)) {
            result.sweptDirs += 1
            onCacheDir(dir)
            return // the sweep owns this whole subtree; nothing inside it is a cache of its own
        }
        val children = dir.listFiles() ?: return
        for (child in children) if (child.isDirectory) walk(child, depth + 1, result, onCacheDir)
    }
}