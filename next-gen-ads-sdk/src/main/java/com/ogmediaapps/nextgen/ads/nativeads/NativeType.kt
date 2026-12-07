package com.ogmediaapps.nextgen.ads.nativeads

import com.ogmediaapps.nextgen.ads.R

enum class NativeType(internal val layoutRes: Int, internal val heightDp: Int) {
    BIG(R.layout.nextgen_native_ad_container, 320),

    SMALL_130(R.layout.nextgen_native_ad_container_small_120, 120),

    SMALL_60(R.layout.nextgen_native_ad_container_small_60, 60),
}
