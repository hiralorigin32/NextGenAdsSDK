package com.ogmediaapps.nextgen.ads.moreapps

data class MoreAppsConfig @JvmOverloads constructor(
    val baseUrl: String,
    val accountName: String,
    val cacheExpiryHours: Int = 24,
)
