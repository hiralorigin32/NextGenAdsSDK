package com.ogmediaapps.nextgen.ads.splash

import android.app.Activity
import android.content.Context
import android.os.Build
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.UpdateAvailability
import com.ogmediaapps.nextgen.ads.NativeAdAnalytics.logDebug
import com.ogmediaapps.nextgen.ads.NativeAdAnalytics.logEventE

object InAppUpdateChecker {

    fun check(
        activity: Activity,
        config: InAppUpdateCheck = InAppUpdateCheck(),
        onPrompt: () -> Unit = {},
        onDone: (forcedDeclined: Boolean) -> Unit = {},
    ) {
        if (!config.enabled) return onDone(false)
        try {
            val manager = AppUpdateManagerFactory.create(activity)
            manager.appUpdateInfo.addOnSuccessListener { info ->
                val availability = info.updateAvailability()
                val available = availability == UpdateAvailability.UPDATE_AVAILABLE ||
                    availability == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS
                if (!available) return@addOnSuccessListener onDone(false)
                val forced = config.minVersionCode > 0 && installedVersionCode(activity) < config.minVersionCode
                val type = if (forced) AppUpdateType.IMMEDIATE else AppUpdateType.FLEXIBLE
                if (!info.isUpdateTypeAllowed(type)) return@addOnSuccessListener onDone(false)

                logEventE(if (type == AppUpdateType.IMMEDIATE) "InAppUpdateImmediateShow" else "InAppUpdateFlexibleShow")
                logDebug("Splash update: starting ${if (type == AppUpdateType.IMMEDIATE) "immediate" else "flexible"} update (forced=$forced)")
                if (type == AppUpdateType.IMMEDIATE) onPrompt()
                val flow = manager.startUpdateFlow(info, activity, AppUpdateOptions.defaultOptions(type))
                if (type == AppUpdateType.FLEXIBLE) {
                    onDone(false)
                } else {
                    flow.addOnSuccessListener { result -> onDone(forced && result == Activity.RESULT_CANCELED) }
                        .addOnFailureListener { onDone(false) }
                }
            }.addOnFailureListener {
                logEventE("InAppUpdateCheckFail")
                logDebug("Splash update: check failed (${it.message})")
                onDone(false)
            }
        } catch (e: Exception) {
            logDebug("Splash update: unavailable (${e.message})")
            onDone(false)
        }
    }

    private fun installedVersionCode(context: Context): Long = try {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()
    } catch (_: Exception) {
        Long.MAX_VALUE
    }

    data class InAppUpdateCheck(val enabled: Boolean = true, val minVersionCode: Int = 0)
}
