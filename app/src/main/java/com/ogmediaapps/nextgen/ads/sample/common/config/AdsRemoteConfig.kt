package com.ogmediaapps.nextgen.ads.sample.common.config

import android.util.Log
import com.ogmediaapps.nextgen.ads.appopen.AppOpenAds
import com.google.firebase.Firebase
import com.google.firebase.remoteconfig.ConfigUpdate
import com.google.firebase.remoteconfig.ConfigUpdateListener
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigException
import com.google.firebase.remoteconfig.remoteConfig
import com.google.firebase.remoteconfig.remoteConfigSettings

object AdsRemoteConfig {

    private const val TAG = "NextGenAds"

    private val remoteConfig: FirebaseRemoteConfig get() = Firebase.remoteConfig

    fun init() {
        remoteConfig.setConfigSettingsAsync(
            remoteConfigSettings {
                // Every launch asks the server, so console changes don't wait for a cache to expire.
                minimumFetchIntervalInSeconds = 0
                fetchTimeoutInSeconds = 10
            }
        )
        listenForUpdates()
        refresh()
    }

    /** Fetches the latest values. Does nothing while a fetch is already running. */
    fun refresh() {
        if (isFetching) return
        isFetching = true
        isReady = false
        remoteConfig.fetchAndActivate().addOnCompleteListener { task ->
            if (!task.isSuccessful) {
                Log.e(TAG, "Remote Config fetch failed; using cached/default values", task.exception)
            }
            applyToAdsConfig()
            isFetching = false
            isReady = true
            val pending = readyCallbacks.toList()
            readyCallbacks.clear()
            pending.forEach { it() }
        }
    }

    /** Applies changes published in the console while the app is open. */
    private fun listenForUpdates() {
        remoteConfig.addOnConfigUpdateListener(object : ConfigUpdateListener {
            override fun onUpdate(configUpdate: ConfigUpdate) {
                Log.e(TAG, "Remote Config updated: ${configUpdate.updatedKeys}")
                remoteConfig.activate().addOnCompleteListener { applyToAdsConfig() }
            }

            override fun onError(error: FirebaseRemoteConfigException) {
                Log.e(TAG, "Remote Config real-time updates failed", error)
            }
        })
    }

    private var isFetching = false
    private var isReady = false
    private val readyCallbacks = mutableListOf<() -> Unit>()

    fun whenReady(callback: () -> Unit) {
        if (isReady) callback() else readyCallbacks.add(callback)
    }

    private fun applyToAdsConfig() {
        AdsConfig.showBanner = getBoolean("showBanner", AdsConfig.showBanner)
        AdsConfig.showNative = getBoolean("showNative", AdsConfig.showNative)
        AdsConfig.showLanguageNative = getBoolean("showLanguageNative", AdsConfig.showLanguageNative)
        AdsConfig.showExitNative = getBoolean("showExitNative", AdsConfig.showExitNative)
        AdsConfig.showBigNativeLanguage = getString("showBigNativeLanguage", AdsConfig.showBigNativeLanguage)
        AdsConfig.showSplashAd = getBoolean("showSplashAd", AdsConfig.showSplashAd)
        AdsConfig.splash_ad = getString("splash_ad", AdsConfig.splash_ad)
        AdsConfig.isInterAdsEnabled = getBoolean("isInterAdsEnabled", AdsConfig.isInterAdsEnabled)
        AdsConfig.interMaxShow = getInt("interMaxShow", AdsConfig.interMaxShow)
        AdsConfig.interGapBetweenInter = getInt("interGapBetweenInter", AdsConfig.interGapBetweenInter)
        AdsConfig.interCountdownMs = getLong("interCountdownMs", AdsConfig.interCountdownMs)
        AdsConfig.isAppOpenEnabled = getBoolean("isAppOpenEnabled", AdsConfig.isAppOpenEnabled)
        AdsConfig.updateCheckEnabled = getBoolean("updateCheckEnabled", AdsConfig.updateCheckEnabled)
        AdsConfig.updateMinVersionCode = getInt("updateMinVersionCode", AdsConfig.updateMinVersionCode)
        AdsConfig.forceUpdate = getBoolean("forceUpdate", AdsConfig.forceUpdate)
        AdsConfig.appUpdateURL = getString("appUpdateURL", AdsConfig.appUpdateURL)

        AppOpenAds.isEnabled = AdsConfig.isAppOpenEnabled

        Log.e(TAG,"showBanner=${AdsConfig.showBanner}")
        Log.e(TAG,"showNative=${AdsConfig.showNative}")
        Log.e(TAG,"showLanguageNative=${AdsConfig.showLanguageNative}")
        Log.e(TAG,"showExitNative=${AdsConfig.showExitNative}")
        Log.e(TAG,"showBigNativeLanguage=${AdsConfig.showBigNativeLanguage}")
        Log.e(TAG,"showSplashAd=${AdsConfig.showSplashAd}")
        Log.e(TAG,"splash_ad=${AdsConfig.splash_ad}")
        Log.e(TAG,"isInterAdsEnabled=${AdsConfig.isInterAdsEnabled}")
        Log.e(TAG,"interMaxShow=${AdsConfig.interMaxShow}")
        Log.e(TAG,"interGapBetweenInter=${AdsConfig.interGapBetweenInter}")
        Log.e(TAG,"interCountdownMs=${AdsConfig.interCountdownMs}")
        Log.e(TAG,"isAppOpenEnabled=${AdsConfig.isAppOpenEnabled}")
        Log.e(TAG,"updateCheckEnabled=${AdsConfig.updateCheckEnabled}")
        Log.e(TAG,"updateMinVersionCode=${AdsConfig.updateMinVersionCode}")
        Log.e(TAG,"forceUpdate=${AdsConfig.forceUpdate}")
        Log.e(TAG,"appUpdateURL=${AdsConfig.appUpdateURL}")

    }

    private fun getBoolean(key: String, default: Boolean): Boolean {
        val value = remoteConfig.getValue(key)
        if (value.source == FirebaseRemoteConfig.VALUE_SOURCE_STATIC) return default
        return runCatching { value.asBoolean() }.getOrElse {
            Log.e(TAG, "Invalid Remote Config value $key=\"${value.asString()}\"; using default $default")
            default
        }
    }

    private fun getString(key: String, default: String): String {
        val value = remoteConfig.getValue(key)
        if (value.source == FirebaseRemoteConfig.VALUE_SOURCE_STATIC) return default
        return value.asString().trim().ifEmpty { default }
    }

    private fun getLong(key: String, default: Long): Long {
        val value = remoteConfig.getValue(key)
        if (value.source == FirebaseRemoteConfig.VALUE_SOURCE_STATIC) return default
        val number = value.asString().trim().toLongOrNull()
        if (number == null || number < 0) {
            Log.e(TAG, "Invalid Remote Config value $key=\"${value.asString()}\"; using default $default")
            return default
        }
        return number
    }

    private fun getInt(key: String, default: Int): Int {
        val value = remoteConfig.getValue(key)
        if (value.source == FirebaseRemoteConfig.VALUE_SOURCE_STATIC) return default
        val number = value.asString().trim().toIntOrNull()
        if (number == null || number < 0) {
            Log.e(TAG, "Invalid Remote Config value $key=\"${value.asString()}\"; using default $default")
            return default
        }
        return number
    }
}
