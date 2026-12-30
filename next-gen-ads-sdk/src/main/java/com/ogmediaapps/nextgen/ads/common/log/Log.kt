package com.ogmediaapps.nextgen.ads.common.log

import android.os.Bundle
import com.ogmediaapps.nextgen.ads.EventLogStore

/** Used in place of android.util.Log: writes to Logcat and keeps the line in [EventLogStore] for debug panels. */
internal object Log {

    fun e(tag: String, message: String, error: Throwable? = null) {
        if (error == null) android.util.Log.e(tag, message) else android.util.Log.e(tag, message, error)
        EventLogStore.add(if (error == null) message else "$message: $error", Bundle.EMPTY)
    }
}
