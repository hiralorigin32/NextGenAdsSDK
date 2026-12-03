package com.ogmediaapps.nextgen.ads.moreapps.api

import com.ogmediaapps.nextgen.ads.common.extensions.appendPathSegment
import com.ogmediaapps.nextgen.ads.common.json.objectSequence
import com.ogmediaapps.nextgen.ads.common.json.optNonBlankString
import com.ogmediaapps.nextgen.ads.common.utils.Obfuscator
import com.ogmediaapps.nextgen.ads.moreapps.model.MoreAppsApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

internal data class MoreAppsApiConfig(val baseUrl: String, val accountName: String, val cacheExpiryHours: Int = 24)

internal object MoreAppsApiClient {
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 15_000
    private val ENDPOINT_PATH = Obfuscator.deobfuscate(byteArrayOf(0x23.toByte(), 0x71.toByte(), 0x1a.toByte(), 0x58.toByte(), 0x5a.toByte(), 0x72.toByte(), 0x1b.toByte(), 0x79.toByte(), 0x3a.toByte()))

    private fun endpointUrl(baseUrl: String): String = baseUrl.appendPathSegment(ENDPOINT_PATH)

    suspend fun fetch(config: MoreAppsApiConfig): List<MoreAppsApp>? = withContext(Dispatchers.IO) {
        runCatching {
            val connection = (URL(endpointUrl(config.baseUrl)).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                doOutput = true
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            }
            try {
                val body = "account_name=${URLEncoder.encode(config.accountName, "UTF-8")}"
                OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { it.write(body) }

                if (connection.responseCode in 200..299) {
                    val response = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    MoreAppsApiParser.parse(response)
                } else {
                    null
                }
            } finally {
                connection.disconnect()
            }
        }.getOrNull()
    }

}

internal object MoreAppsApiParser {
    fun parse(json: String?): List<MoreAppsApp> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val root = JSONObject(json)
            val data = root.optJSONArray("DATA") ?: JSONArray()
            data.objectSequence().mapNotNull(::parseApp).toList()
        }.getOrDefault(emptyList())
    }

    private fun parseApp(json: JSONObject): MoreAppsApp? {
        val storeUrl = json.optNonBlankString("app_link") ?: return null
        val title = json.optNonBlankString("app_name") ?: return null
        return MoreAppsApp(
            packageName = storeUrl.substringAfter("id=", storeUrl), title = title, ctaText = "Install", storeUrl = storeUrl,
            iconUrl = json.optNonBlankString("app_icon"),
            description = json.optNonBlankString("app_description"),
            bannerUrl = json.optNonBlankString("app_banner"),
        )
    }
}
