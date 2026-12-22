package com.ogmediaapps.nextgen.ads.sample.nativeads

import android.content.res.Configuration
import android.view.LayoutInflater
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.ogmediaapps.nextgen.ads.NextGenAds
import com.ogmediaapps.nextgen.ads.appopen.AppOpenAds
import com.ogmediaapps.nextgen.ads.nativeads.NativeType
import com.ogmediaapps.nextgen.ads.sample.common.AdCallback
import com.ogmediaapps.nextgen.ads.sample.common.config.AdsConfig
import com.ogmediaapps.nextgen.ads.sample.databinding.DialogExitBinding

class ExitDialog(
    private val activity: AppCompatActivity,
    private val onExit: () -> Unit = { activity.finishAffinity() },
) {

    private val dialog = BottomSheetDialog(activity)
    private val binding = DialogExitBinding.inflate(LayoutInflater.from(activity))

    init {
        dialog.setContentView(binding.root)

        val nightMode = activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        dialog.window?.let { window ->
            WindowCompat.getInsetsController(window, window.decorView)
                .isAppearanceLightNavigationBars = nightMode != Configuration.UI_MODE_NIGHT_YES
        }

        dialog.behavior.skipCollapsed = true

        binding.btnDialogCancel.setOnClickListener {
            NextGenAds.logEvent("ExitDialogCancelClick")
            dialog.dismiss()
        }

        binding.btnDialogExit.setOnClickListener {
            NextGenAds.logEvent("ExitDialogExitClick")
            dialog.dismiss()
            onExit()
        }

        dialog.setOnDismissListener { AppOpenAds.unsuppress() }

        loadNativeAd()
    }

    fun show() {
        if (dialog.isShowing) return

        if (binding.dialogNativeAdContainer.visibility != View.VISIBLE) loadNativeAd()

        AppOpenAds.suppress()
        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        NextGenAds.logEvent("ExitDialogShow")
        dialog.show()
    }

    private fun loadNativeAd() {
        NextGenAds.showNative(
            activity,
            binding.dialogNativeAdContainer,
            AdsConfig.EXIT_NATIVE_ID,
            NativeType.BIG,
            AdsConfig.showExitNative,
            AdsConfig.exitNativeShowMoreApp,
            AdsConfig.exitNativeOnlyShowMoreApp,
            AdCallback("ExitDialogNative"),
            heightDp = AdsConfig.nativeBigHeightDp,
        )
    }
}
