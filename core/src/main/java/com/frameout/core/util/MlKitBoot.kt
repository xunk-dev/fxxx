package com.frameout.core.util

import android.content.Context
import com.google.mlkit.common.sdkinternal.MlKitContext

object MlKitBoot {
    fun ensure(context: Context) {
        try {
            MlKitContext.initializeIfNeeded(context.applicationContext)
        } catch (e: Throwable) {
            DiagLog.append("mlkit", "init failed ${e.javaClass.simpleName}: ${e.message}")
        }
    }
}
