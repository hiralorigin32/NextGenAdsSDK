package com.ogmediaapps.nextgen.ads.sample.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.ActivityManager
import android.app.PendingIntent
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import android.os.Bundle
import com.ogmediaapps.nextgen.ads.NextGenAds
import com.ogmediaapps.nextgen.ads.sample.R
import com.ogmediaapps.nextgen.ads.sample.main.MainActivity
import com.ogmediaapps.nextgen.ads.sample.splash.SplashActivity


class FirebaseMSGService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        NextGenAds.logEvent("fcm_new_token")
    }

    override fun onMessageReceived(message: RemoteMessage) {
        createNotificationChannel()

        if (message.notification != null) {
            val data = message.data
            var strKey: String? = null
            var strValue: String? = null
            for ((key, value) in data) {
                NextGenAds.logEvent("fcm_data_received", Bundle().apply {
                    putString("key", key.take(40))
                    putString("value", value.take(100))
                })
                strKey = key
                strValue = value
            }
            showNotification(
                message.notification?.title, message.notification?.body, strKey, strValue
            )
        }

    }

    private fun showNotification(
        title: String?, message: String?, strKey: String?, strValue: String?
    ) {
        val targetActivity = if (isAppInForeground()) {
            MainActivity::class.java
        } else {
            SplashActivity::class.java
        }

        val intent = Intent(applicationContext, targetActivity)
        intent.putExtra(EXTRA_FROM_NOTIFICATION, true)
        intent.putExtra("IsShowRate", false)
        if (strKey != null && strValue != null) {
            intent.putExtra("key", strKey)
            intent.putExtra("value", strValue)
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val builder = NotificationCompat.Builder(applicationContext, NOTIFICATION_CHANNEL_ID)
            .setContentTitle(title).setContentText(message)
            .setSmallIcon(R.mipmap.origin_next_gen_logo).setAutoCancel(true)
            .setVibrate(longArrayOf(1000, 1000, 1000, 1000, 1000)).setOnlyAlertOnce(true)
            .setContentIntent(pendingIntent)
        val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        val notificationChannel = NotificationChannel(
            NOTIFICATION_CHANNEL_ID, NOTIFICATION_CHANNEL_NAME, NotificationManager.IMPORTANCE_HIGH
        )
        notificationManager.createNotificationChannel(notificationChannel)
        notificationManager.notify(0, builder.build())
    }

    private fun isAppInForeground(): Boolean {
        val info = ActivityManager.RunningAppProcessInfo()
        ActivityManager.getMyMemoryState(info)
        return info.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
    }

    private fun createNotificationChannel() {
        val notificationManager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_HIGH
        )
        notificationManager.createNotificationChannel(channel)
    }

    companion object {
        const val EXTRA_FROM_NOTIFICATION = "from_notification"

        private const val CHANNEL_ID = "HEADS_UP_NOTIFICATION"
        private const val CHANNEL_NAME = "HEADS_UP_NOTIFICATION"

        private const val NOTIFICATION_CHANNEL_ID = "NOTIFICATION_CHANNEL"
        private const val NOTIFICATION_CHANNEL_NAME = "ADS_NOTIFICATION"
    }

}
