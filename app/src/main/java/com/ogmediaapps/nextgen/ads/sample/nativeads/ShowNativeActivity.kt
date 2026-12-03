package com.ogmediaapps.nextgen.ads.sample.nativeads

import androidx.activity.addCallback
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.ViewGroup
import androidx.activity.enableEdgeToEdge
import com.ogmediaapps.nextgen.ads.sample.common.BaseActivity
import com.ogmediaapps.nextgen.ads.sample.common.AdCallback
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.ogmediaapps.nextgen.ads.NextGenAds
import com.ogmediaapps.nextgen.ads.nativeads.NativeType
import com.ogmediaapps.nextgen.ads.sample.R
import com.ogmediaapps.nextgen.ads.sample.common.config.AdsConfig
import com.ogmediaapps.nextgen.ads.sample.databinding.ActivityShowNativeBinding

class ShowNativeActivity : BaseActivity() {

    private lateinit var binding: ActivityShowNativeBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        logScreenEvent("Create")
        onBackPressedDispatcher.addCallback(this) {
            logScreenEvent("Back")
            finish()
        }
        enableEdgeToEdge()
        binding = ActivityShowNativeBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applySystemBarInsets()

        val type = nativeTypeFromIntent()
        setupHeader(binding.header, type.labelRes())

        NextGenAds.showNative(
            this,
            binding.nativeContainer as ViewGroup,
            AdsConfig.NATIVE_AD_UNIT_ID,
            type,
            AdsConfig.showNative,
            AdsConfig.nativeShowMoreApp,
            AdsConfig.nativeOnlyShowMoreApp,
            AdCallback("ShowNative"),
        )
    }

    private fun nativeTypeFromIntent(): NativeType {
        val name = intent.getStringExtra(EXTRA_NATIVE_TYPE)
        return NativeType.entries.firstOrNull { it.name == name } ?: NativeType.BIG
    }

    private fun NativeType.labelRes(): Int = when (this) {
        NativeType.BIG -> R.string.btn_big_native
        NativeType.SMALL_130 -> R.string.btn_small_native_130
        NativeType.SMALL_60 -> R.string.btn_small_native_60
    }

    private fun applySystemBarInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
    }

    companion object {
        private const val EXTRA_NATIVE_TYPE = "extra_native_type"

        fun newIntent(context: Context, type: NativeType): Intent =
            Intent(context, ShowNativeActivity::class.java).putExtra(EXTRA_NATIVE_TYPE, type.name)
    }
}
