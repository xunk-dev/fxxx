package com.frameout.core.util

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build

/** Logs why the previous process died (native crash, OOM kill, ANR, self kill...) into the diagnostic log. */
object ExitReasonLog {
    fun record(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        runCatching {
            val am = context.getSystemService(ActivityManager::class.java) ?: return
            val prefs = context.getSharedPreferences("exit_reason_log", Context.MODE_PRIVATE)
            val last = prefs.getLong("last_ts", 0L)
            val fresh = am.getHistoricalProcessExitReasons(context.packageName, 0, 5).filter { it.timestamp > last }
            fresh.sortedBy { it.timestamp }.forEach { info ->
                DiagLog.append("exit", "${name(info.reason)} status=${info.status} importance=${info.importance} rssKb=${info.rss} desc=${info.description}")
            }
            fresh.maxOfOrNull { it.timestamp }?.let { prefs.edit().putLong("last_ts", it).apply() }
        }
    }

    private fun name(reason: Int): String = when (reason) {
        ApplicationExitInfo.REASON_CRASH -> "CRASH"
        ApplicationExitInfo.REASON_CRASH_NATIVE -> "CRASH_NATIVE"
        ApplicationExitInfo.REASON_ANR -> "ANR"
        ApplicationExitInfo.REASON_LOW_MEMORY -> "LOW_MEMORY"
        ApplicationExitInfo.REASON_SIGNALED -> "SIGNALED"
        ApplicationExitInfo.REASON_EXIT_SELF -> "EXIT_SELF"
        ApplicationExitInfo.REASON_USER_REQUESTED -> "USER_REQUESTED"
        ApplicationExitInfo.REASON_USER_STOPPED -> "USER_STOPPED"
        ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "EXCESSIVE_RESOURCE_USAGE"
        ApplicationExitInfo.REASON_DEPENDENCY_DIED -> "DEPENDENCY_DIED"
        ApplicationExitInfo.REASON_PERMISSION_CHANGE -> "PERMISSION_CHANGE"
        else -> "OTHER($reason)"
    }
}
