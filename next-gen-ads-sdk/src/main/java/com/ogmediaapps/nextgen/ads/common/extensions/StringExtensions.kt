package com.ogmediaapps.nextgen.ads.common.extensions

internal fun String?.nonBlankOrNull(): String? = this?.takeIf { it.isNotBlank() }

internal fun String.toSafeFileName(): String = replace(Regex("[^A-Za-z0-9]"), "_")

internal fun String.toFirebaseEventName(maxLength: Int = 40): String = replace(Regex("[^A-Za-z0-9_]"), "_").let { if (it.firstOrNull()?.isDigit() == true) "_$it" else it }
    .take(maxLength)

internal fun String.appendPathSegment(pathSegment: String): String =
    "${trimEnd('/')}/${pathSegment.trimStart('/')}"
