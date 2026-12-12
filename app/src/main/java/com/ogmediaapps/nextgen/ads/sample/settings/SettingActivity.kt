package com.ogmediaapps.nextgen.ads.sample.settings

import androidx.activity.addCallback
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

import com.ogmediaapps.nextgen.ads.sample.R
import com.ogmediaapps.nextgen.ads.sample.common.BaseActivity
import com.ogmediaapps.nextgen.ads.sample.databinding.ActivitySettingBinding
import com.ogmediaapps.nextgen.ads.sample.language.NextGenLanguage

class SettingActivity : BaseActivity() {

    private lateinit var binding: ActivitySettingBinding
    private val viewModel: SettingViewModel by viewModels { SettingViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        binding = ActivitySettingBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applySystemBarInsets()
        setupHeader(binding.header, R.string.settings_title)

        binding.cardLanguage.setOnClickListener {
            logScreenEvent("LanguageClick")
            startActivity(NextGenLanguage.createIntent(this))
        }
        binding.cardRate.setOnClickListener {
            logScreenEvent("RateClick")
            RateDialog.show(this)
        }
        setupThemeOptions()

        logScreenEvent("Create")
        onBackPressedDispatcher.addCallback(this) {
            logScreenEvent("Back")
            finish()
        }

    }

    override fun onResume() {
        super.onResume()
        val language = viewModel.currentLanguage() ?: return
        binding.tvCurrentLanguage.text = language.nativeName
        binding.tvCurrentFlag.text = language.flag
    }

    private fun setupThemeOptions() {
        binding.themeGroup.check(
            when (viewModel.currentTheme()) {
                ThemeMode.SYSTEM -> R.id.rbThemeSystem
                ThemeMode.LIGHT -> R.id.rbThemeLight
                ThemeMode.DARK -> R.id.rbThemeDark
            }
        )
        binding.themeGroup.setOnCheckedChangeListener { _, checkedId ->
            val mode = when (checkedId) {
                R.id.rbThemeLight -> ThemeMode.LIGHT
                R.id.rbThemeDark -> ThemeMode.DARK
                else -> ThemeMode.SYSTEM
            }
            if (viewModel.isCurrentTheme(mode)) return@setOnCheckedChangeListener
            logScreenEvent("Theme" + mode.name.lowercase().replaceFirstChar(Char::uppercase) + "Click")
            viewModel.saveTheme(mode)
        }
    }

    private fun applySystemBarInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
    }
}
