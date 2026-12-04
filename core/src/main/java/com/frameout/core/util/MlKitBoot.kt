package com.frameout.core.util

import android.content.Context
import com.google.mlkit.common.sdkinternal.MlKitContext

object MlKitBoot {
    @Volatile private var appContext: Context? = null
    @Volatile private var reported = false

    fun ensure(context: Context) {
        val app = context.applicationContext ?: context
        appContext = app
        init(app)
    }

    /** Call before any ML Kit getClient(): re-initializes if the context was never set. */
    fun ready() {
        if (isInitialized()) return
        appContext?.let { init(it) }
    }

    private fun isInitialized(): Boolean = try {
        MlKitContext.getInstance()
        true
    } catch (_: IllegalStateException) {
        false
    }

    private fun init(app: Context) {
        try {
            MlKitContext.initializeIfNeeded(app)
        } catch (e: Throwable) {
            DiagLog.append("mlkit", "init failed ${e.javaClass.simpleName}: ${e.message}")
            return
        }
        if (!isInitialized() && !reported) {
            reported = true
            DiagLog.append("mlkit", "initializeIfNeeded returned but context still missing")
        }
    }
}
