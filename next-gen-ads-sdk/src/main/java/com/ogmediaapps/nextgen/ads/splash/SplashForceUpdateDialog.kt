package com.ogmediaapps.nextgen.ads.splash

import android.app.Activity
import android.app.Dialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import com.ogmediaapps.nextgen.ads.NextGenAds
import com.ogmediaapps.nextgen.ads.R
import androidx.core.graphics.drawable.toDrawable
import androidx.core.net.toUri

object SplashForceUpdateDialog {

    fun show(activity: Activity, newAppUrl: String): Dialog {
        val frame = FrameLayout(activity)
        val view = LayoutInflater.from(activity).inflate(R.layout.update_dialog, frame, true)

        runCatching {
            view.findViewById<ImageView>(R.id.ivDialogLogo).setImageDrawable(activity.packageManager.getApplicationIcon(activity.applicationInfo))
            view.findViewById<TextView>(R.id.tvDialogHeading).text = activity.applicationInfo.loadLabel(activity.packageManager)
        }

        view.findViewById<TextView>(R.id.btnUpdateApp).setOnClickListener {
            open(activity, newAppUrl)
        }


        return Dialog(activity).apply {
            setCancelable(false)
            setCanceledOnTouchOutside(false)
            setContentView(frame, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            window?.setBackgroundDrawable(Color.TRANSPARENT.toDrawable())
            window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            show()
            NextGenAds.logEvent("ForceUpdateDialogShow")
        }
    }

    private fun open(activity: Activity, url: String) {
        try {
            activity.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
        } catch (_: ActivityNotFoundException) {
            // Nothing can open the link; the dialog stays on screen
        }
    }
}
