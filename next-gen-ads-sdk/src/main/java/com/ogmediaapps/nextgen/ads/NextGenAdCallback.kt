package com.ogmediaapps.nextgen.ads

interface NextGenAdCallback {
    fun onAdRequested() {}

    fun onAdLoaded() {}

    fun onAdFailedToLoad(code: String, message: String) {}

    fun onAdShowed() {}

    fun onAdClicked() {}

    fun onAdFailedToShow(message: String) {}

    fun onAdDismissed() {}

    fun onMoreAppsShowed() {}

    fun onMoreAppsClicked() {}

    fun onAdHidden() {}
}
