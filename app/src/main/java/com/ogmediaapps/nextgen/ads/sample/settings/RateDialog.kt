package com.ogmediaapps.nextgen.ads.sample.settings

import android.app.Activity
import android.app.Dialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.Toast
import com.ogmediaapps.nextgen.ads.NextGenAds
import com.ogmediaapps.nextgen.ads.sample.R
import com.ogmediaapps.nextgen.ads.sample.databinding.DialogRateBinding

object RateDialog {

    private const val GOOD_RATING = 4
    private val EMOJIS = listOf("😢", "😭", "😟", "😐", "😊", "😍")

    fun show(activity: Activity) {
        val binding = DialogRateBinding.inflate(LayoutInflater.from(activity))
        val dialog = Dialog(activity).apply {
            setContentView(binding.root)
            window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            window?.setLayout(
                (activity.resources.displayMetrics.widthPixels * 0.88f).toInt(),
                ViewGroup.LayoutParams.WRAP_CONTENT,
            )
        }

        val stars = listOf(binding.star1, binding.star2, binding.star3, binding.star4, binding.star5)
        var rating = 0

        fun render() {
            stars.forEachIndexed { index, star ->
                star.setImageResource(if (index < rating) R.drawable.ic_star_filled else R.drawable.ic_star_outline)
            }
            binding.tvRateEmoji.text = EMOJIS[rating]
            binding.btnRateAction.isEnabled = rating > 0
            binding.btnRateAction.setText(if (rating >= GOOD_RATING) R.string.rate_on_play_store else R.string.rate_give_feedback)
        }

        stars.forEachIndexed { index, star ->
            star.setOnClickListener {
                rating = index + 1
                NextGenAds.logEvent("RateDialogStarClick", Bundle().apply { putInt("rating", rating) })
                render()
            }
        }

        binding.btnRateAction.setOnClickListener {
            NextGenAds.logEvent("RateDialogSubmitClick", Bundle().apply { putInt("rating", rating) })
            dialog.dismiss()
            if (rating >= GOOD_RATING) openPlayStore(activity) else FeedbackActivity.start(activity, rating)
        }
        binding.btnRateClose.setOnClickListener {
            NextGenAds.logEvent("RateDialogCloseClick")
            dialog.dismiss()
        }

        render()
        NextGenAds.logEvent("RateDialogShow")
        dialog.show()
    }

    private fun openPlayStore(activity: Activity) {
        val packageName = activity.packageName
        val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName"))
            .setPackage("com.android.vending")
        val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$packageName"))
        try {
            activity.startActivity(market)
        } catch (_: ActivityNotFoundException) {
            try {
                activity.startActivity(web)
            } catch (_: ActivityNotFoundException) {
                NextGenAds.logEvent("RateDialogStoreFail")
                Toast.makeText(activity, R.string.rate_no_store, Toast.LENGTH_SHORT).show()
            }
        }
    }
}
