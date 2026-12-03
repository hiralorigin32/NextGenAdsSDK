package com.ogmediaapps.nextgen.ads.moreapps.model

import androidx.annotation.DrawableRes

data class MoreAppsApp(
    val packageName: String,
    val title: String,
    val ctaText: String,
    val storeUrl: String,
    val iconUrl: String? = null,
    @param:DrawableRes val iconRes: Int? = null,
    val description: String? = null,
    val bannerUrl: String? = null,
)
