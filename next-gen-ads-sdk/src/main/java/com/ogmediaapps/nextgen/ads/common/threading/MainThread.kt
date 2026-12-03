package com.ogmediaapps.nextgen.ads.common.threading

import android.os.Handler
import android.os.Looper

private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

internal fun runOnMainThread(action: () -> Unit) {
    if (Looper.myLooper() == Looper.getMainLooper()) {
        action()
    } else {
        mainHandler.post(action)
    }
}

internal fun postToMainThread(action: () -> Unit) {
    mainHandler.post(action)
}
