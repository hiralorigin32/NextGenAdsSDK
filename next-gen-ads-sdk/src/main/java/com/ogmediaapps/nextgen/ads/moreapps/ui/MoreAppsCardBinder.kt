package com.ogmediaapps.nextgen.ads.moreapps.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import com.ogmediaapps.nextgen.ads.common.log.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import com.bumptech.glide.Glide
import com.ogmediaapps.nextgen.ads.NextGenAds.TAG
import com.ogmediaapps.nextgen.ads.NextGenAds
import com.ogmediaapps.nextgen.ads.R
import com.ogmediaapps.nextgen.ads.common.utils.CtaStyler
import com.ogmediaapps.nextgen.ads.moreapps.model.MoreAppsApp

internal object MoreAppsCardBinder {

    enum class CardStyle(val layoutRes: Int, val heightDp: Int) {
        BANNER(R.layout.nextgen_more_apps_card_banner, 50),

        SMALL_72(R.layout.nextgen_more_apps_card_small_60, 72),

        SMALL_120(R.layout.nextgen_more_apps_card_small_120, 120),

        MEDIUM(R.layout.nextgen_more_apps_card_1, 250),
        ;

        companion object {
            fun forHeight(slotHeightDp: Int): CardStyle = when {
                slotHeightDp >= MEDIUM.heightDp -> MEDIUM
                slotHeightDp >= SMALL_120.heightDp -> SMALL_120
                else -> BANNER
            }
        }
    }

    fun inflate(parent: ViewGroup, style: CardStyle, app: MoreAppsApp, onClick: () -> Unit = {}): View {
        val card = LayoutInflater.from(parent.context).inflate(style.layoutRes, parent, false)
        bind(card, app, onClick)
        return card
    }

    fun bind(card: View, app: MoreAppsApp, onClick: () -> Unit = {}) {
        val icon = card.findViewById<ImageView>(R.id.nextgen_more_apps_icon)
        val title = card.findViewById<TextView>(R.id.nextgen_more_apps_title)
        val description: TextView? = card.findViewById(R.id.nextgen_more_apps_description)
        val media: ImageView? = card.findViewById(R.id.nextgen_more_apps_media)
        val cta = card.findViewById<TextView>(R.id.nextgen_more_apps_cta)

        title.text = app.title
        cta.text = app.ctaText
        CtaStyler.apply(cta, NextGenAds.ctaShape)
        bindAppIcon(icon, app)

        description?.apply {
            text = app.description
            visibility = if (app.description.isNullOrBlank()) View.GONE else View.VISIBLE
        }

        media?.let { mediaView ->
            if (app.bannerUrl != null) loadImage(mediaView, app.bannerUrl) else bindAppIcon(mediaView, app)
        }

        val openStore = View.OnClickListener {
            onClick()
            launchStoreUrl(card, app.storeUrl)
        }
        card.setOnClickListener(openStore)
        cta.setOnClickListener(openStore)
    }

    private fun bindAppIcon(view: ImageView, app: MoreAppsApp) {
        when {
            app.iconRes != null -> view.setImageResource(app.iconRes)
            app.iconUrl != null -> loadImage(view, app.iconUrl)
            else -> view.setImageDrawable(null)
        }
    }

    private fun loadImage(target: ImageView, url: String) {
        Glide.with(target).load(url).into(target)
    }

    private fun launchStoreUrl(view: View, storeUrl: String) {
        val activity = view.context.findActivity()
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(storeUrl))
        if (activity == null) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { (activity ?: view.context.applicationContext).startActivity(intent) }
            .onFailure { Log.e(TAG, "Could not open More Apps link: $storeUrl", it) }
    }

    private fun Context.findActivity(): Activity? =
        generateSequence(this) { (it as? ContextWrapper)?.baseContext }.filterIsInstance<Activity>().firstOrNull()
}
