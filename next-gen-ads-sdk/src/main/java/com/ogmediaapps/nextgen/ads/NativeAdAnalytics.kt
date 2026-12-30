package com.ogmediaapps.nextgen.ads

import android.os.Bundle
import com.ogmediaapps.nextgen.ads.common.log.Log
import com.google.firebase.analytics.analytics
import com.google.firebase.Firebase
import com.ogmediaapps.nextgen.ads.common.extensions.toFirebaseEventName
import com.ogmediaapps.eventbox.OGEventBoxLog
import com.ogmediaapps.nextgen.ads.appopen.AppOpenAds


internal object NativeAdAnalytics {

    const val DEFAULT_DEV_TAG = "NextGenAds"
    const val FIREBASE_EVENT_TAG = "NextGenAds"

    @Volatile
    var isLogEnabled = false

    // Ad load and show steps are written to Logcat only; they are not analytics events
    fun logRequested(placement: String, adUnitId: String? = null, attempt: String? = null) =
        logAd(placement, "requested", "ad_unit_id" to adUnitId, "attempt" to attempt)

    fun logLoaded(placement: String, adUnitId: String? = null, loadTimeMs: Long? = null) =
        logAd(placement, "loaded", "ad_unit_id" to adUnitId, "load_time_ms" to loadTimeMs)

    fun logFailed(placement: String, adUnitId: String? = null, code: Any? = null, reason: String? = null, loadTimeMs: Long? = null, stage: String? = null) =
        logAd(placement, "failed", "ad_unit_id" to adUnitId, "error_code" to code, "error_reason" to reason, "load_time_ms" to loadTimeMs, "stage" to stage)

    fun logShowFailed(placement: String, code: Any? = null, reason: String? = null) =
        logAd(placement, "show_failed", "error_code" to code, "error_reason" to reason)

    fun logClicked(placement: String) {
        AppOpenAds.onAdClicked()
        logEventE("${placement}_clicked")
    }
    fun logShowed(placement: String) = logAd(placement, "showed")
    // No event, but App Open must know the user is leaving through an ad
    fun onMoreAppsClicked() = AppOpenAds.onAdClicked()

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
            android.util.Log.e(FIREBASE_EVENT_TAG, "event_name = $name")
            EventLogStore.add(name, params)
            Firebase.analytics.logEvent(name, params)
            OGEventBoxLog.log(name, params)
        } catch (e: Exception) {
            systemLogE(FIREBASE_EVENT_TAG, "logEventE failed: ${e.message}")
        }
    }

    private fun logAd(placement: String, step: String, vararg details: Pair<String, Any?>) {
        val text = details.filter { it.second != null }.joinToString { "${it.first}=${it.second}" }
        logDebug("${placement}_$step $text".trim())
    }

    private fun sanitizeEventName(raw: String): String {
        val sanitized = raw.toFirebaseEventName()
        if (sanitized != raw) {
            Log.e(DEFAULT_DEV_TAG, "Event name \"$raw\" is not a valid Firebase Analytics event name; logging as \"$sanitized\" instead.")
        }
        return sanitized
    }
}