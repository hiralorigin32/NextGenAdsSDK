package com.ogmediaapps.nextgen.ads

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import androidx.core.content.edit
import com.google.firebase.Firebase
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.analytics.analytics
import com.ogmediaapps.nextgen.ads.NativeAdAnalytics.logDebug
import com.ogmediaapps.nextgen.ads.NextGenAds.TAG

object NextGenPaidEventManager {
    private lateinit var appContext: Context
    private lateinit var sharedPref: SharedPreferences
    private lateinit var firebaseAnalytics: FirebaseAnalytics

    // Thresholds in micros
    private const val THRESHOLD_001_MICROS = 10_000L    // $0.01
    private const val THRESHOLD_005_MICROS = 50_000L    // $0.05
    private const val THRESHOLD_01_MICROS = 100_000L    // $0.10

    // SharedPreferences keys
    private const val PREF_CACHE_001 = "troas_cache_micros_001"
    private const val PREF_CACHE_005 = "troas_cache_micros_005"
    private const val PREF_CACHE_01 = "troas_cache_micros_01"
    private const val PREF_ENABLED = "troas_tracking_enabled"

    // Event names
    private const val EVENT_001 = "Total_Ads_Revenue_001"
    private const val EVENT_005 = "Total_Ads_Revenue_005"
    private const val EVENT_01 = "Total_Ads_Revenue_01"

    // In-memory cache of the pref, defaults to true until init() loads the real value
    @Volatile
    private var isPaidEventTrackingEnabled: Boolean = true


    // MUST call once from Application class
    fun init(context: Context) {
        appContext = context.applicationContext
        sharedPref = appContext.getSharedPreferences("PaidEvtMgr", Context.MODE_PRIVATE)
        firebaseAnalytics = Firebase.analytics
        isPaidEventTrackingEnabled = sharedPref.getBoolean(PREF_ENABLED, true)
        logDebug(TAG, "NextGenPaidEventManager initialized, trackingEnabled=$isPaidEventTrackingEnabled")
    }

    fun setPaidEventTrackingEnabled(enabled: Boolean) {
        isPaidEventTrackingEnabled = enabled
        if (::sharedPref.isInitialized) {
            sharedPref.edit(commit = true) { putBoolean(PREF_ENABLED, enabled) }
        }
        logDebug(TAG, "PaidEventTrackingEnabled set to $enabled")
    }

    fun isPaidEventTrackingEnabled(): Boolean = isPaidEventTrackingEnabled

    @Synchronized
    fun trackAdRevenueMicros(valueMicros: Long, currencyCode: String?) {
        if (!::appContext.isInitialized || !::sharedPref.isInitialized || !::firebaseAnalytics.isInitialized) {
            logDebug(TAG, "NextGenPaidEventManager NOT initialized")
            return
        }
        if (!isPaidEventTrackingEnabled()) {
            logDebug(TAG, "NextGenPaidEventManager tracking disabled, skipping")
            return
        }
        logDebug(TAG, "Fetch Values: adRevenue micros: $valueMicros, currency: $currencyCode")
        if (valueMicros <= 0L) return
        val safeCurrency = currencyCode ?: "USD"
        logDebug(TAG, "Final Values: adRevenue micros: $valueMicros, currency: $safeCurrency")
        processThreshold(prefKey = PREF_CACHE_001, thresholdMicros = THRESHOLD_001_MICROS, eventName = EVENT_001, incomingMicros = valueMicros, currency = safeCurrency)
        processThreshold(prefKey = PREF_CACHE_005, thresholdMicros = THRESHOLD_005_MICROS, eventName = EVENT_005, incomingMicros = valueMicros, currency = safeCurrency)
        processThreshold(prefKey = PREF_CACHE_01, thresholdMicros = THRESHOLD_01_MICROS, eventName = EVENT_01, incomingMicros = valueMicros, currency = safeCurrency)
    }

    private fun processThreshold(prefKey: String, thresholdMicros: Long, eventName: String, incomingMicros: Long, currency: String) {
        val storedMicros = sharedPref.getLong(prefKey, 0L)
        val newMicros = storedMicros + incomingMicros
        logDebug(TAG, "[$eventName] Stored=$storedMicros, Incoming=$incomingMicros, NewTotal=$newMicros, Threshold=$thresholdMicros")
        if (newMicros >= thresholdMicros) {
            val value = newMicros / 1_000_000.0
            logDebug(TAG, "[$eventName] Threshold hit -> Sending Firebase: $value $currency")
            logPaidEvent(eventName = eventName, value = value, currency = currency)
            sharedPref.edit(commit = true) { putLong(prefKey, 0L) }
        } else {
            sharedPref.edit(commit = true) { putLong(prefKey, newMicros) }
        }
    }

    private fun logPaidEvent(eventName: String, value: Double, currency: String) {
        try {
            if (!::firebaseAnalytics.isInitialized) return
            val bundle = Bundle().apply {
                putDouble(FirebaseAnalytics.Param.VALUE, value)
                putString(FirebaseAnalytics.Param.CURRENCY, currency)
            }
            firebaseAnalytics.logEvent(eventName, bundle)
            logDebug(TAG, "Firebase Event Logged: $eventName = $value $currency")
        } catch (e: Exception) {
            logDebug(TAG, "Firebase logEvent failed: ${e.message}")
        }
    }
}