package com.frameout.app.security

import com.frameout.app.BuildConfig
import com.frameout.core.util.DiagLog

internal object IntegrityLog {
    fun detail(message: String) {
        if (BuildConfig.DEBUG) DiagLog.append("integrity", message)
    }
}
