package com.ogmediaapps.nextgen.ads.gdpr

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.util.Log
import com.google.android.ump.ConsentDebugSettings
import com.google.android.ump.ConsentForm
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.FormError
import com.google.android.ump.UserMessagingPlatform
import com.ogmediaapps.nextgen.ads.NextGenAds
import com.ogmediaapps.nextgen.ads.appopen.AppOpenAds

class GDPRConsentManager private constructor(context: Context) {

    companion object {
        @Volatile
        private var INSTANCE: GDPRConsentManager? = null

        private var consentForm: ConsentForm? = null

        private const val LOG_TAG = "NextGenAds"

        fun init(context: Context): GDPRConsentManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: GDPRConsentManager(context.applicationContext).also { INSTANCE = it }
            }
        }

        val instance: GDPRConsentManager
            get() = INSTANCE
                ?: throw IllegalStateException("GDPRConsentManager is not initialized. Call GDPRConsentManager.init(context) first.")
    }

    private val consentInformation: ConsentInformation =
        UserMessagingPlatform.getConsentInformation(context)

    private val testDeviceIds = LinkedHashSet<String>()

    @Volatile
    var debugGeographyEea: Boolean = true

    @Volatile
    var resetConsentOnRequest: Boolean = false

    fun setTestDeviceIds(vararg deviceIds: String) = setTestDeviceIds(deviceIds.asList())

    fun setTestDeviceIds(deviceIds: Collection<String>) {
        synchronized(testDeviceIds) {
            testDeviceIds.clear()
            deviceIds.mapNotNull { it.trim().takeIf(String::isNotEmpty) }.forEach(testDeviceIds::add)
        }
    }

    fun addTestDeviceId(deviceId: String) {
        deviceId.trim().takeIf { it.isNotEmpty() }?.let { synchronized(testDeviceIds) { testDeviceIds.add(it) } }
    }

    val isConsentFormAvailable: Boolean
        get() = consentInformation.isConsentFormAvailable

    val isConsentRequired: Boolean
        get() = consentInformation.consentStatus == ConsentInformation.ConsentStatus.REQUIRED

    val canRequestAds: Boolean
        get() = consentInformation.canRequestAds()

    val isPrivacyOptionsRequired: Boolean
        get() = consentInformation.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    fun requestGDPRDialog(activity: Activity, onFormReady: () -> Unit = {}) {
        if (resetConsentOnRequest) resetConsent()

        trackFireLog("GDPR_Dialog_Frm_Continue_Act")

        val params = ConsentRequestParameters.Builder().setTagForUnderAgeOfConsent(false).apply {
            val ids = synchronized(testDeviceIds) { testDeviceIds.toList() }
            if (ids.isNotEmpty()) {
                setConsentDebugSettings(
                    ConsentDebugSettings.Builder(activity).apply {
                        if (debugGeographyEea) setDebugGeography(ConsentDebugSettings.DebugGeography.DEBUG_GEOGRAPHY_EEA)
                        ids.forEach { addTestDeviceHashedId(it) }
                    }.build(),
                )
            }
        }.build()

        consentInformation.requestConsentInfoUpdate(activity, params, {
            trackFireLog("GDPR_Preload_Request")
            loadConsentForm(activity, onFormReady)
        }, { requestConsentError ->
            trackFireLog("GDPR_Dialog_Failed", requestConsentError.message)
        })
    }

    private fun loadConsentForm(activity: Activity, onFormReady: () -> Unit) {
        if (!isConsentFormAvailable) return trackFireLog("GDPR_Dialog_NotAvailable")
        if (!isConsentRequired) return trackFireLog("GDPR_Not_Required")

        trackFireLog("GDPR_Dialog_Preloaded")
        UserMessagingPlatform.loadConsentForm(activity, { form ->
            consentForm = form
            trackFireLog("GDPR_Dialog_Load_Success")
            onFormReady()
        }, { formError ->
            trackFireLog("GDPR_Dialog_FailedToLoad", formError.message)
        })
    }

    fun showConsentForm(activity: Activity, onComplete: (FormError?) -> Unit = {}) {
        val form = consentForm
        if (form == null) {
            trackFireLog("GDPR_Dialog_No_Form")
            return onComplete(null)
        }
        consentForm = null
        AppOpenAds.suppress()
        form.show(activity) { formError ->
            AppOpenAds.unsuppress()
            if (formError != null) {
                trackFireLog("GDPR_Dialog_Dismiss_WithError", formError.message)
            } else {
                trackFireLog("GDPR_Dialog_Dismiss")
            }
            onComplete(formError)
        }
    }

    fun showPrivacyOptionsForm(
        activity: Activity,
        onConsentFormDismissedListener: ConsentForm.OnConsentFormDismissedListener,
    ) {
        AppOpenAds.suppress()
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { formError ->
            AppOpenAds.unsuppress()
            onConsentFormDismissedListener.onConsentFormDismissed(formError)
        }
    }

    fun resetConsent() = consentInformation.reset()

    private fun trackFireLog(event: String, error: String? = null) {
        Log.e(LOG_TAG, if (error != null) "$event: $error" else event)
        NextGenAds.logEvent(event, Bundle().apply { if (error != null) putString("error", error.take(100)) })
    }
}

val Context.gdprConsentManager: GDPRConsentManager
    get() = GDPRConsentManager.init(this)
