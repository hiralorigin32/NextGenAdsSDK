package com.ogmediaapps.nextgen.ads.moreapps.cache

import android.content.Context
import com.ogmediaapps.nextgen.ads.moreapps.model.MoreAppsApp
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

internal class MoreAppsCache(private val context: Context) {

    private fun cacheFile(accountName: String): File =
        File(context.cacheDir, "more_apps_${accountName.replace(Regex("[^A-Za-z0-9]"), "_")}.json")

    fun read(accountName: String, cacheExpiryHours: Int = 24): List<MoreAppsApp>? = runCatching {
        val file = cacheFile(accountName)
        if (!file.exists()) return null
        if (System.currentTimeMillis() - file.lastModified() > TimeUnit.HOURS.toMillis(cacheExpiryHours.toLong())) {
            return null
        }
        val array = JSONArray(file.readText(Charsets.UTF_8))
        (0 until array.length()).map { index ->
            val obj = array.getJSONObject(index)
            MoreAppsApp(
                packageName = obj.getString("packageName"),
                title = obj.getString("title"),
                ctaText = obj.getString("ctaText"),
                storeUrl = obj.getString("storeUrl"),
                iconUrl = obj.optNonBlankString("iconUrl"),
                iconRes = if (obj.has("iconRes")) obj.getInt("iconRes") else null,
                description = obj.optNonBlankString("description"),
                bannerUrl = obj.optNonBlankString("bannerUrl"),
            )
        }
    }.getOrNull()

    fun write(accountName: String, apps: List<MoreAppsApp>) {
        runCatching {
            val array = JSONArray()
            apps.forEach { app ->
                array.put(
                    JSONObject().apply {
                        put("packageName", app.packageName)
                        put("title", app.title)
                        put("ctaText", app.ctaText)
                        put("storeUrl", app.storeUrl)
                        app.iconUrl?.let { put("iconUrl", it) }
                        app.iconRes?.let { put("iconRes", it) }
                        app.description?.let { put("description", it) }
                        app.bannerUrl?.let { put("bannerUrl", it) }
                    },
                )
            }
            cacheFile(accountName).writeText(array.toString(), Charsets.UTF_8)
        }
    }

    fun clear(accountName: String) {
        cacheFile(accountName).delete()
    }

    private fun JSONObject.optNonBlankString(name: String): String? =
        if (has(name) && !isNull(name)) optString(name).takeIf { it.isNotBlank() } else null
}
