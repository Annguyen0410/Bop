package com.example.twoaccmess

import android.content.Context
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale

/**
 * Parallel app spaces: several complete, isolated Bop profiles on one phone.
 *
 * One *space* inside Bop is one signed-in web account. One *app space* is a whole Bop of its own —
 * its own spaces, its own settings, notes and pictures — the way a parallel-space tool clones an app
 * beside the original. Opening Bop lands straight inside the app space that was used last.
 *
 * The Main app space is the profile this app has always had: its settings file, space index, avatars
 * and WebView storage keep their original names and locations, so upgrading keeps every login. Every
 * other app space owns a subdirectory of its own and a namespace that is prefixed onto each slot's
 * WebView storage suffix (`messenger_a` becomes `work_messenger_a`), which is the whole isolation
 * story: separate files, separate cookie jars, separate site storage, nothing shared but this
 * registry.
 *
 * The registry (`filesDir/app-spaces.json`) is deliberately the only shared file and carries no
 * account data: ids, names and which one is active. The active id is also mirrored into
 * `filesDir/active-app-space`, because the web-slot processes read it at start-up — before any
 * WebView exists — to pick their storage suffix.
 *
 * The rules below the storage calls are pure so they can be unit-tested without a device.
 */
object AppSpaces {
    const val MAIN = "main"
    const val MAIN_NAME = "Main"
    const val NAME_MAX = 40
    const val ID_MAX = 24

    private const val REGISTRY = "app-spaces.json"
    private const val ACTIVE = "active-app-space"
    private const val DIR = "app-spaces"

    data class AppSpace(val id: String, val name: String, val createdAt: Long)

    // ---- pure rules ---------------------------------------------------------------------------

    fun isValidId(value: String?): Boolean =
        value != null && value.length <= ID_MAX && Regex("^[a-z0-9][a-z0-9-]*$").matches(value)

    /** One line, bounded, never blank. `null` rather than a name nobody chose. */
    fun cleanName(value: String?): String? =
        value?.replace(Regex("\\s+"), " ")?.trim()?.take(NAME_MAX)?.takeIf { it.isNotEmpty() }

    /** A directory-safe id taken from the name; names with no usable letters give `space`. */
    fun slugFor(name: String): String {
        val slug = name.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "-")
            .trim('-').take(ID_MAX)
        return if (slug.isNotEmpty() && slug[0].isLetterOrDigit()) slug else "space"
    }

    /**
     * A unique id for a new app space. The suffix has to survive the [ID_MAX] cut: appending `-2`
     * to a 24-character slug and then truncating to 24 would yield the same slug forever.
     */
    fun uniqueId(name: String, taken: Set<String>): String {
        val base = slugFor(name)
        if (base !in taken) return base
        var suffix = 2
        while (true) {
            val tail = "-$suffix"
            val head = base.take((ID_MAX - tail.length).coerceAtLeast(1)).trimEnd('-')
            val candidate = (head.ifEmpty { base.take(1) } + tail).take(ID_MAX)
            if (candidate !in taken) return candidate
            suffix += 1
        }
    }

    /**
     * The prefix every storage name of this app space carries. Main is empty on purpose: its names are
     * the ones this app has always written, and a rename of those is how an upgrade would log people
     * out. A suffix like `work_messenger_a` is a legal WebView storage suffix (`[a-z0-9_]`).
     */
    fun namespace(id: String): String =
        if (id == MAIN) "" else id.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]"), "_") + "_"

    /** Parses the registry; a missing, unreadable or hand-edited file always yields Main. */
    fun parseRegistry(json: String?): List<AppSpace> {
        val spaces = try {
            val array = JSONArray(json ?: "[]")
            (0 until array.length()).mapNotNull { index ->
                val value = array.optJSONObject(index) ?: return@mapNotNull null
                val id = value.optString("id")
                val name = cleanName(value.optString("name"))
                if (isValidId(id) && name != null) AppSpace(id, name, value.optLong("createdAt")) else null
            }
        } catch (_: Exception) {
            emptyList()
        }
        val unique = LinkedHashMap<String, AppSpace>()
        spaces.forEach { if (!unique.containsKey(it.id)) unique[it.id] = it }
        if (!unique.containsKey(MAIN)) unique[MAIN] = AppSpace(MAIN, MAIN_NAME, 0)
        return unique.values.toList()
    }

    fun encodeRegistry(spaces: List<AppSpace>): String = JSONArray().also { array ->
        spaces.forEach { space -> array.put(JSONObject().put("id", space.id).put("name", space.name).put("createdAt", space.createdAt)) }
    }.toString()

    /** Ids of the web-slot processes this app space owns; only those may be closed on a switch. */
    fun isWebSlotProcess(processName: String): Boolean = processName.contains(":messenger_")

    // ---- storage ------------------------------------------------------------------------------

    /** The app space's own directory. Main is the app's ordinary storage, exactly where it always was. */
    fun dir(context: Context, id: String): File =
        if (id == MAIN) context.filesDir else File(context.filesDir, "$DIR/$id")

    fun noBackupDir(context: Context, id: String): File =
        if (id == MAIN) context.noBackupFilesDir else File(context.noBackupFilesDir, "$DIR/$id")

    /** A file inside the *active* app space; the hub only ever talks to the one it is in. */
    fun file(context: Context, name: String): File = File(dir(context, activeId(context)), name)

    fun activeId(context: Context): String = try {
        File(context.filesDir, ACTIVE).readText().trim().takeIf { isValidId(it) } ?: MAIN
    } catch (_: Exception) {
        MAIN
    }

    fun setActive(context: Context, id: String): Boolean {
        if (!isValidId(id) || id != MAIN && !dir(context, id).let { it.isDirectory || it.mkdirs() }) return false
        return try {
            val file = AtomicFile(File(context.filesDir, ACTIVE))
            val stream = file.startWrite()
            try {
                stream.write(id.toByteArray())
                file.finishWrite(stream)
            } catch (failure: Exception) {
                file.failWrite(stream)
                throw failure
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun list(context: Context): List<AppSpace> = try {
        parseRegistry(File(context.filesDir, REGISTRY).readText())
    } catch (_: Exception) {
        parseRegistry(null)
    }

    private fun writeRegistry(context: Context, spaces: List<AppSpace>) {
        val file = AtomicFile(File(context.filesDir, REGISTRY))
        val stream = file.startWrite()
        try {
            stream.write(encodeRegistry(spaces).toByteArray())
            file.finishWrite(stream)
        } catch (failure: Exception) {
            file.failWrite(stream)
            throw failure
        }
    }

    /** Creates an app space and its empty storage. Names are unique the way a person reads them. */
    fun create(context: Context, name: String?, now: Long = System.currentTimeMillis()): AppSpace? {
        val clean = cleanName(name) ?: return null
        val spaces = list(context)
        if (spaces.any { it.name.lowercase(Locale.ROOT) == clean.lowercase(Locale.ROOT) }) return null
        val taken = spaces.map { it.id }.toSet()
        val id = uniqueId(clean, taken)
        val fresh = AppSpace(id, clean, now)
        writeRegistry(context, spaces + fresh)
        dir(context, id).mkdirs()
        noBackupDir(context, id).mkdirs()
        return fresh
    }

    fun rename(context: Context, id: String, name: String?): Boolean {
        val clean = cleanName(name) ?: return false
        val spaces = list(context)
        val target = spaces.firstOrNull { it.id == id } ?: return false
        if (spaces.any { it.id != id && it.name.lowercase(Locale.ROOT) == clean.lowercase(Locale.ROOT) }) return false
        writeRegistry(context, spaces.map { if (it.id == id) target.copy(name = clean) else it })
        return true
    }

    /**
     * Removes an app space's own storage — settings, notes, pictures, session index. Main is permanent
     * (it is the profile this install has always had) and the active one cannot be deleted from under
     * itself. Saved web logins live in the WebView engine's own directories; those are swept by name
     * where the engine names them after the slot suffix, best effort, and never touched for Main.
     */
    fun delete(context: Context, id: String): Boolean {
        if (id == MAIN || id == activeId(context)) return false
        val spaces = list(context)
        if (spaces.none { it.id == id }) return false
        // Remove the files before dropping the registry entry, so a failed delete cannot leave an
        // orphaned profile that no longer shows up in the switcher.
        val data = File(context.filesDir, "$DIR/$id")
        val noBackup = File(context.noBackupFilesDir, "$DIR/$id")
        if (data.exists() && !data.deleteRecursively()) return false
        if (noBackup.exists() && !noBackup.deleteRecursively()) return false
        sweepWebViewData(context, id)
        writeRegistry(context, spaces.filterNot { it.id == id })
        return true
    }

    /**
     * Best-effort erasure of one app space's browser storage. The engine names its WebView data
     * directories after the storage suffix, so anything carrying this app space's namespace belongs to
     * it. Directories the engine names differently are left alone rather than guessed at — deleting
     * another app space's logins on a naming guess is exactly the mistake this guard exists against.
     */
    private fun sweepWebViewData(context: Context, id: String) {
        val namespace = namespace(id)
        if (namespace.isEmpty()) return
        val root = File(context.applicationInfo.dataDir)
        root.listFiles()?.forEach { entry ->
            if (entry.isDirectory && entry.name.contains("${namespace}messenger_")) entry.deleteRecursively()
        }
    }
}