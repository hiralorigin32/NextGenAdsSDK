package com.ogmediaapps.nextgen.ads

import android.os.Bundle
import android.util.Log
import com.google.firebase.analytics.analytics
import com.google.firebase.Firebase
import com.ogmediaapps.nextgen.ads.common.extensions.toFirebaseEventName
import com.ogmediaapps.eventbox.OGEventBoxLog
import com.ogmediaapps.nextgen.ads.appopen.AppOpenAds


internal object NativeAdAnalytics {

    const val DEFAULT_DEV_TAG = "NextGenAds"
    const val FIREBASE_EVENT_TAG = "NextGenAds-FA"

    @Volatile
    var isLogEnabled = false

    fun logRequested(placement: String, adUnitId: String? = null, attempt: String? = null) =
        log(placement, "requested", bundleOf("ad_unit_id" to adUnitId, "attempt" to attempt))

    fun logLoaded(placement: String, adUnitId: String? = null, loadTimeMs: Long? = null) =
        log(placement, "loaded", bundleOf("ad_unit_id" to adUnitId, "load_time_ms" to loadTimeMs))


    fun logFailed(placement: String, adUnitId: String? = null, code: Any? = null, reason: String? = null, loadTimeMs: Long? = null, stage: String? = null) =
        log(placement, "failed", bundleOf("ad_unit_id" to adUnitId, "error_code" to code, "error_reason" to reason, "load_time_ms" to loadTimeMs, "stage" to stage))

    fun logShowFailed(placement: String, code: Any? = null, reason: String? = null) =
        log(placement, "show_failed", bundleOf("error_code" to code, "error_reason" to reason))

    fun logReload(placement: String, reason: String) = log(placement, "reload", bundleOf("reason" to reason))
    fun logClicked(placement: String) {
        AppOpenAds.onAdClicked()
        log(placement, "clicked")
    }
    fun logShowed(placement: String) = log(placement, "showed")
    fun logMoreShowed(placement: String) = log(placement, "more_showed")
    fun logMoreClicked(placement: String) {
        AppOpenAds.onAdClicked()
        log(placement, "more_clicked")
    }

    fun logDebug(message: String?) = logDebug(DEFAULT_DEV_TAG, message)

    fun logDebug(tag: String?, message: String?) {
        try {
            Log.e(if (tag.isNullOrEmpty()) DEFAULT_DEV_TAG else tag, "$message")
        } catch (_: Exception) {
            systemLogE(message)
        }
    }

    fun systemLogE(message: String?) = systemLogE(DEFAULT_DEV_TAG, message)

    fun systemLogE(tag: String, message: String?) {
        try {
            Log.e(tag, "$message")
        } catch (_: Exception) {
        }
    }

    fun logEventE(eventName: String, params: Bundle = Bundle()) {
        try {
            val name = sanitizeEventName(eventName)
            logDebug(FIREBASE_EVENT_TAG, "event_name = $name")
            EventLogStore.add(name, params)
            Firebase.analytics.logEvent(name, params)
            OGEventBoxLog.log(name, params)
        } catch (e: Exception) {
            systemLogE(FIREBASE_EVENT_TAG, "logEventE failed: ${e.message}")
        }
    }

    private fun log(placement: String, suffix: String, params: Bundle = Bundle()) = logEventE("${placement}_$suffix", params)

    private fun bundleOf(vararg pairs: Pair<String, Any?>) = Bundle().apply {
        pairs.forEach { (key, value) ->
            when (value) {
                null -> Unit
                is Int -> putInt(key, value)
                is Long -> putLong(key, value)
                else -> putString(key, value.toString().take(100))
            }
        }
    }

    private fun sanitizeEventName(raw: String): String {
        val sanitized = raw.toFirebaseEventName()
        if (sanitized != raw) {
            Log.e(DEFAULT_DEV_TAG, "Event name \"$raw\" is not a valid Firebase Analytics event name; logging as \"$sanitized\" instead.")
        }
        return sanitized
    }
}