package com.ogmediaapps.nextgen.ads.nativeads

import android.view.ViewGroup
import com.ogmediaapps.nextgen.ads.R

enum class NativeType(internal val layoutRes: Int, internal val heightDp: Int) {

    BIG(R.layout.nextgen_native_ad_container, 320),

    SMALL_130(R.layout.nextgen_native_ad_container_small_120, 120),

    SMALL_60(R.layout.nextgen_native_ad_container_small_60, 60),

    /** Fills the whole container. The screen around it, and its close button, belong to the app. */
    FULL_SCREEN(R.layout.nextgen_native_ad_container_fullscreen, ViewGroup.LayoutParams.MATCH_PARENT),
}
