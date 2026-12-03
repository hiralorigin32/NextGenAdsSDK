package com.ogmediaapps.nextgen.ads.moreapps.repository

import android.content.Context
import com.ogmediaapps.nextgen.ads.moreapps.api.MoreAppsApiClient
import com.ogmediaapps.nextgen.ads.moreapps.api.MoreAppsApiConfig
import com.ogmediaapps.nextgen.ads.moreapps.cache.MoreAppsCache
import com.ogmediaapps.nextgen.ads.moreapps.model.MoreAppsApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class MoreAppsRepository(
    context: Context,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
    private val cache = MoreAppsCache(context)
    private val fetchMutex = Mutex()

    private val _moreApps = MutableStateFlow<List<MoreAppsApp>>(emptyList())
    val moreApps: StateFlow<List<MoreAppsApp>> = _moreApps.asStateFlow()

    private val isRefreshing = MutableStateFlow(false)

    private var currentConfig: MoreAppsApiConfig? = null

    fun setFallback(apps: List<MoreAppsApp>) {
        if (_moreApps.value.isEmpty()) _moreApps.value = apps
    }

    fun configure(baseUrl: String, accountName: String, cacheExpiryHours: Int = 24) {
        val newConfig = MoreAppsApiConfig(baseUrl, accountName, cacheExpiryHours)
        if (currentConfig != newConfig) {
            currentConfig = newConfig
            refresh(newConfig)
        }
    }

    fun resolve(): List<MoreAppsApp> = _moreApps.value

    suspend fun await(): List<MoreAppsApp> {
        isRefreshing.first { !it }
        if (_moreApps.value.isEmpty()) {
            currentConfig?.let { refresh(it) }
            isRefreshing.first { !it }
        }
        return _moreApps.value
    }

    private fun refresh(config: MoreAppsApiConfig) {
        isRefreshing.value = true
        scope.launch {
            try {
                fetchMutex.withLock {
                    val cachedApps = cache.read(config.accountName, config.cacheExpiryHours)
                    if (!cachedApps.isNullOrEmpty()) {
                        _moreApps.value = cachedApps
                        return@withLock
                    }

                    val fetchedApps = MoreAppsApiClient.fetch(config)
                    if (!fetchedApps.isNullOrEmpty()) {
                        _moreApps.value = fetchedApps
                        cache.write(config.accountName, fetchedApps)
                    }
                }
            } finally {
                isRefreshing.value = false
            }
        }
    }
}
