package com.ogmediaapps.nextgen.ads.sample.common

import android.util.Log
import com.ogmediaapps.nextgen.ads.NextGenAdCallback
open class AdCallback(private val name: String) : NextGenAdCallback {
    override fun onAdRequested() = log("requested")
    override fun onAdLoaded() = log("loaded")
    override fun onAdFailedToLoad(code: String, message: String) = log("failed: $code $message")
    override fun onAdShowed() = log("showed")
    override fun onAdFailedToShow(message: String) = log("failed to show: $message")
    override fun onAdClicked() = log("clicked")
    override fun onAdDismissed() = log("dismissed")
    override fun onMoreAppsShowed() = log("More Apps showed")
    override fun onMoreAppsClicked() = log("More Apps clicked")
    override fun onAdHidden() = log("hidden / nothing to show")

    private fun log(what: String) {
        Log.e("AdCallback", "$name: $what")
    }
}
