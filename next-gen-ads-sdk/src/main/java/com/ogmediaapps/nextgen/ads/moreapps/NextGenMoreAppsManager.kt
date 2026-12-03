package com.ogmediaapps.nextgen.ads.moreapps

import android.content.Context
import com.ogmediaapps.nextgen.ads.moreapps.model.MoreAppsApp
import com.ogmediaapps.nextgen.ads.moreapps.repository.MoreAppsRepository
import kotlinx.coroutines.flow.StateFlow

object NextGenMoreAppsManager {

    internal var repository: MoreAppsRepository? = null
        private set

    fun initialize(context: Context) {
        if (repository == null) {
            repository = MoreAppsRepository(context.applicationContext)
        }
    }

    fun configureMoreAppsApi(baseUrl: String, accountName: String, cacheExpiryHours: Int = 24) {
        requireRepository().configure(baseUrl, accountName, cacheExpiryHours)
    }

    fun setMoreAppsFallback(apps: List<MoreAppsApp>) {
        requireRepository().setFallback(apps)
    }

    fun observeMoreApps(): StateFlow<List<MoreAppsApp>> = requireRepository().moreApps

    suspend fun getMoreApps(): List<MoreAppsApp> = observeMoreApps().value

    internal fun resolve(): List<MoreAppsApp> = repository?.resolve() ?: emptyList()

    internal suspend fun awaitApps(): List<MoreAppsApp> = repository?.await() ?: emptyList()

    private fun requireRepository(): MoreAppsRepository =
        checkNotNull(repository) { "NextGenMoreAppsManager.initialize(context) must be called first." }
}
