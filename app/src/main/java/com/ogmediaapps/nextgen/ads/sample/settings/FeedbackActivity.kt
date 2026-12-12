package com.ogmediaapps.nextgen.ads.sample.settings

import androidx.activity.addCallback
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.chip.Chip

import com.ogmediaapps.nextgen.ads.appopen.AppOpenAds
import com.ogmediaapps.nextgen.ads.sample.R
import com.ogmediaapps.nextgen.ads.sample.common.BaseActivity
import com.ogmediaapps.nextgen.ads.sample.databinding.ActivityFeedbackBinding

class FeedbackActivity : BaseActivity() {

    private lateinit var binding: ActivityFeedbackBinding
    private val viewModel: FeedbackViewModel by viewModels { FeedbackViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        logScreenEvent("Create")
        onBackPressedDispatcher.addCallback(this) {
            logScreenEvent("Back")
            finish()
        }
        enableEdgeToEdge()
        binding = ActivityFeedbackBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applySystemBarInsets()
        setupHeader(binding.header, R.string.feedback_header)

        addCategoryChips()
        binding.btnSubmit.setOnClickListener { submit() }

    }

    private fun applySystemBarInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
    }

    private fun addCategoryChips() {
        val inflater = LayoutInflater.from(this)
        resources.getStringArray(R.array.feedback_categories).forEach { category ->
            val chip = inflater.inflate(R.layout.item_feedback_chip, binding.chipGroupFeedback, false) as Chip
            chip.text = category
            binding.chipGroupFeedback.addView(chip)
        }
    }

    private fun submit() {
        logScreenEvent("SubmitClick")
        val categories = binding.chipGroupFeedback.checkedChipIds.map { id -> findViewById<Chip>(id).text.toString() }
        when (val result = viewModel.validate(categories, binding.etFeedback.text.toString())) {
            is FeedbackViewModel.Validation.Invalid -> Toast.makeText(this, result.message, Toast.LENGTH_SHORT).show()
            is FeedbackViewModel.Validation.Valid -> {
                logScreenEvent("Submitted", Bundle().apply {
                    putInt("rating", rating)
                    putString("categories", result.categories.joinToString(",").take(100))
                    putInt("text_length", result.message.length)
                })
                if (sendEmail(result.categories, result.message)) {

                    // not show open ads
                    AppOpenAds.skipAppOpen()

                    finish()
                }
            }
        }
    }

    private val rating get() = viewModel.rating

    private fun sendEmail(categories: List<String>, message: String): Boolean {
        val appName = getString(R.string.app_name)
        val version = runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull() ?: "-"
        val body = getString(
            R.string.feedback_email_body,
            appName, version, rating, categories.joinToString(", "), message,
            "${Build.MANUFACTURER} ${Build.MODEL}", Build.VERSION.RELEASE,
        )
        val recipient = getString(R.string.feedback_email).trim()

        val email = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).apply {
            if (recipient.isNotEmpty()) putExtra(Intent.EXTRA_EMAIL, arrayOf(recipient))
            putExtra(Intent.EXTRA_SUBJECT, getString(R.string.feedback_email_subject, appName))
            putExtra(Intent.EXTRA_TEXT, body)
        }
        val opened = listOf(Intent(email).setPackage(GMAIL_PACKAGE), email).any { intent ->
            try {
                startActivity(intent)
                true
            } catch (_: ActivityNotFoundException) {
                false
            }
        }
        if (!opened) logScreenEvent("EmailFail")
        if (!opened) Toast.makeText(this, R.string.feedback_no_email_app, Toast.LENGTH_SHORT).show()
        return opened
    }

    companion object {
        internal const val EXTRA_RATING = "extra_rating"
        private const val GMAIL_PACKAGE = "com.google.android.gm"

        fun start(context: Context, rating: Int) {
            context.startActivity(Intent(context, FeedbackActivity::class.java).putExtra(EXTRA_RATING, rating))
        }
    }
}
