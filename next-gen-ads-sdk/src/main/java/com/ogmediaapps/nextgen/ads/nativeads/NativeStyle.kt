package com.ogmediaapps.nextgen.ads.nativeads

import com.ogmediaapps.nextgen.ads.R

/** Layout of a [NativeType.BIG] ad and its More Apps card. The small types have one layout each and ignore it. */
enum class NativeStyle(internal val layoutRes: Int, internal val moreAppsLayoutRes: Int) {
    STYLE_1(R.layout.nextgen_native_ad_view_1, R.layout.nextgen_more_apps_card_1),

    STYLE_2(R.layout.nextgen_native_ad_view_2, R.layout.nextgen_more_apps_card_2),

    STYLE_3(R.layout.nextgen_native_ad_view_3, R.layout.nextgen_more_apps_card_3),

    STYLE_4(R.layout.nextgen_native_ad_view_4, R.layout.nextgen_more_apps_card_4),

    STYLE_5(R.layout.nextgen_native_ad_view_5, R.layout.nextgen_more_apps_card_5),
    STYLE_6(R.layout.nextgen_native_ad_view_6, R.layout.nextgen_more_apps_card_6),
}
