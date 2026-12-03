package com.example.twoaccmess

import android.app.Application
import android.content.Context
import android.os.Build
import android.webkit.WebView
import java.io.File

/**
 * Per-account browser isolation. It runs in the private `:messenger_a` / `:messenger_b` process and
 * never throws: an isolation failure has to reach the screen as text, not as a process crash.
 */
object WebSessionRuntime {
    @Volatile private var prepared = false
    @Volatile private var accountValue: AccountId? = null
    @Volatile private var isolationFailureValue: String? = null

    val account: AccountId? get() = accountValue
    val isolationFailure: String? get() = isolationFailureValue
    val isolated: Boolean get() = accountValue != null && isolationFailureValue == null

    /**
     * Called from [Application.attachBaseContext], i.e. before content providers, CookieManager or any
     * WebView can initialize Chromium, so the suffix really applies to this process' data directory.
     */
    fun prepare(application: Application) {
        if (prepared) return
        prepared = true
        if (Build.VERSION.SDK_INT < WebSessionPolicy.MIN_ANDROID) return
        val process = processName()
        val id = WebSessionPolicy.accountForProcess(application.packageName, process)
        accountValue = id
        // Any other process keeps the default directory and must never create a WebView.
        if (id == null) return
        try {
            // The app space that was active when this process started decides which storage this slot
            // gets. Switching app spaces closes every web process first, so a process can never serve
            // one app space's page out of another app space's cookie jar.
            WebView.setDataDirectorySuffix(WebSessionPolicy.dataSuffix(id, AppSpaces.activeId(application)))
        } catch (failure: Throwable) {
            isolationFailureValue = describe(failure)
        }
        record(application, id, WebSessionReport.STAGE_PREPARED, detail = isolationFailureValue ?: "")
    }

    /**
     * Closes every web-slot process of this app. Only a web slot has its own browser storage, and
     * switching app spaces must not leave one alive holding the previous app space's cookie jar —
     * its storage suffix was fixed at process start and cannot change underneath it. The hub process
     * is never in this list.
     */
    fun closeWebProcesses(context: Context) {
        try {
            val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager ?: return
            for (process in manager.runningAppProcesses.orEmpty()) {
                if (!AppSpaces.isWebSlotProcess(process.processName)) continue
                android.os.Process.killProcess(process.pid)
            }
        } catch (_: Throwable) {
            // A process that refuses to die is Android's business: its activity is already closed, and
            // the next open starts a fresh process that reads the new app space.
        }
    }

    fun processName(): String = try {
        if (Build.VERSION.SDK_INT >= 28) Application.getProcessName() ?: "-"
        else "pid ${android.os.Process.myPid()}"
    } catch (_: Throwable) {
        "-"
    }

    /**
     * Engine version for the report. This loads the WebView provider on purpose: a broken engine then
     * fails inside this guarded call (before the activity builds a page) instead of mid-navigation.
     */
    fun engineVersion(): String? = try {
        if (Build.VERSION.SDK_INT >= 26) WebView.getCurrentWebViewPackage()?.versionName else null
    } catch (_: Throwable) {
        null
    }

    /** Rewrites the status file for this account so the hub screen can show what happened off-process. */
    fun record(context: Context, id: AccountId, stage: String, detail: String = "") {
        val status = WebSessionStatus(
            account = id,
            process = processName(),
            sdk = Build.VERSION.SDK_INT,
            suffix = WebSessionPolicy.dataSuffix(id, AppSpaces.activeId(context)),
            isolationFailure = if (id.legacy) isolationFailureValue else null,
            stage = stage,
            detail = detail.replace('\n', ' ').take(400),
            engine = engineVersion(),
            recordedAt = System.currentTimeMillis(),
        )
        try {
            statusFile(context, id).writeText(WebSessionReport.encode(status))
        } catch (_: Throwable) {
            // A missing status file only costs diagnostics.
        }
    }

    /** Records a handled failure and stores it for the next app start. */
    fun failure(context: Context, id: AccountId, label: String, failure: Throwable) {
        record(context, id, WebSessionReport.STAGE_ERROR, detail = "$label · ${describe(failure)}")
        CrashLog.write(context, "web session ${id.name} · $label", failure)
    }

    fun read(context: Context, id: AccountId): WebSessionStatus? = try {
        val file = statusFile(context, id)
        if (file.exists()) WebSessionReport.decode(file.readText()) else null
    } catch (_: Throwable) {
        null
    }

    fun statusFile(context: Context, id: AccountId) = AppSpaces.file(context, WebSessionReport.file(id))

    private fun describe(failure: Throwable) = "${failure.javaClass.simpleName}: ${failure.message ?: "no message"}"
}
