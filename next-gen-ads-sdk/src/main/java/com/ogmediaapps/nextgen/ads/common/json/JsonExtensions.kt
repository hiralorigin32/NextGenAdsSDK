package com.ogmediaapps.nextgen.ads.common.json

import com.ogmediaapps.nextgen.ads.common.extensions.nonBlankOrNull
import org.json.JSONArray
import org.json.JSONObject

internal fun JSONObject.optNonBlankString(name: String): String? = optString(name, "").nonBlankOrNull()

internal fun JSONObject.optNonBlankStringList(name: String): List<String> {
    val array = optJSONArray(name) ?: return emptyList()
    return (0 until array.length()).mapNotNull { index -> (array.opt(index) as? String)?.trim().nonBlankOrNull() }.distinct()
}

internal fun JSONObject.objectSequence(): Sequence<Pair<String, JSONObject>> = keys().asSequence().mapNotNull { key ->
    optJSONObject(key)?.let { key to it }
}

internal fun JSONArray.objectSequence(): Sequence<JSONObject> = (0 until length()).asSequence().mapNotNull { index -> optJSONObject(index) }

internal fun Map<String, String>.toJsonString(): String =
    JSONObject().also { json ->
        forEach { (key, value) -> json.put(key, value) }
    }.toString()

internal fun String?.toStringMap(): Map<String, String> {
    if (isNullOrBlank()) return emptyMap()
    return runCatching {
        val json = JSONObject(this)
        buildMap {
            json.keys().asSequence().forEach { key ->
                put(key, json.getString(key))
            }
        }
    }.getOrDefault(emptyMap())
}
