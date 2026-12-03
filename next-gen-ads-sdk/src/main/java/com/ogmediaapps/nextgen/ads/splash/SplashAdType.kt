package com.ogmediaapps.nextgen.ads.splash

enum class SplashAdType(val value: String, internal val steps: List<SplashAds.Format>) {
    INTER_THEN_OPEN("inter_then_open", listOf(SplashAds.Format.INTER, SplashAds.Format.OPEN)),

    OPEN_THEN_INTER("open_then_inter", listOf(SplashAds.Format.OPEN, SplashAds.Format.INTER)),

    INTER_ONLY("inter_only", listOf(SplashAds.Format.INTER)),

    OPEN_ONLY("open_only", listOf(SplashAds.Format.OPEN)),
    ;

    companion object {
        @JvmStatic
        fun from(value: String?): SplashAdType =
            entries.firstOrNull { it.value.equals(value?.trim(), ignoreCase = true) } ?: INTER_THEN_OPEN
    }
}
