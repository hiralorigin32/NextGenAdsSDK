package com.ogmediaapps.nextgen.ads

import com.google.android.libraries.ads.mobile.sdk.common.AdValue
import com.google.android.libraries.ads.mobile.sdk.rewarded.RewardItem

interface NextGenAdCallback {
    fun onAdRequested() {}

    fun onAdLoaded() {}

    fun onAdFailedToLoad(code: String, message: String) {}

    fun onAdShowed() {}

    fun onAdClicked() {}

    /** Revenue of an impression of a Google ad; called on the main thread. Never called for More Apps. */
    fun onAdPaid(adValue: AdValue) {}

    /** Rewarded ads only: the user earned the reward; called on the main thread. */
    fun onUserEarnedReward(reward: RewardItem) {}

    fun onAdFailedToShow(message: String) {}

    fun onAdDismissed() {}

    fun onMoreAppsShowed() {}

    fun onMoreAppsClicked() {}

    fun onAdHidden() {}
}
