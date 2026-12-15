package com.ogmediaapps.nextgen.ads

import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.google.android.libraries.ads.mobile.sdk.common.AdValue
import com.google.android.libraries.ads.mobile.sdk.initialization.AdapterStatus
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationStatus
import com.ogmediaapps.nextgen.ads.NextGenAds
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
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * NextGenAdsManager
 *
 * Manages Mobile Ads SDK initialization and readiness state.
 */
object NextGenAdsManager {

    @Volatile
    private var appContext: Context? = null

    private var appId: String = ""
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val initMutex = Mutex()

    private val isInitializing = AtomicBoolean(false)

    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()
    val isReadyToLoad: Boolean get() = _isReady.value

    private val _status = MutableStateFlow<InitializationStatus?>(null)
    val status: StateFlow<InitializationStatus?> = _status.asStateFlow()

    /**
     * Optional callback invoked when the SDK successfully initializes and is ready to load ads.
     * Useful for preloading ads immediately after initialization.
     */
    var onAdsReadyAction: ((Context) -> Unit)? = null

    /**
     * Optional callback to track paid ad events. 
     * Implement this to route ad revenue data to your analytics provider.
     */
    var paidEventTracker: ((AdValue) -> Unit)? = null

    fun setAppID(googleAppId: String): NextGenAdsManager = apply {
        this.appId = googleAppId
    }

    fun isInitialized(): Boolean = _isReady.value || _status.value != null

    @JvmStatic
    fun initialize(context: Context) {
        if (_isReady.value) return
        val googleAppId = appId.takeUnless { it.isBlank() } ?: context.getGoogleAppId().orEmpty()
        if (googleAppId.isEmpty()) {
            Log.e("NextGenAdsManager", "Initialization failed: AppID not found")
            _isReady.value = false
            isInitializing.set(false)
            return
        }
        if (!isInitializing.compareAndSet(false, true)) return
        appContext = context.applicationContext

        scope.launch(Dispatchers.Default) {
            initMutex.withLock {
                if (_isReady.value) {
                    isInitializing.set(false)
                    return@withLock
                }
                try {
                    val currentStatus = runCatching { MobileAds.getInitializationStatus() }.getOrNull()
                    val alreadyReady = currentStatus?.adapterStatusMap?.values?.any { it.initializationState == AdapterStatus.InitializationState.COMPLETE } ?: false
                    if (alreadyReady) {
                        applyInitializationStatus(context, currentStatus, alreadyInitialized = true)
                        isInitializing.set(false)
                    } else {
                        NextGenAds.logEvent("MobileAds_initialize_request")
                        val initConfig = InitializationConfig.Builder(googleAppId).build()
                        MobileAds.initialize(appContext!!, initConfig) { initStatus ->
                            applyInitializationStatus(context, initStatus)
                            isInitializing.set(false)
                        }
                    }
                } catch (e: Exception) {
                    Log.e("NextGenAdsManager", "Initialization failed: ${e.message}", e)
                    _isReady.value = false
                    isInitializing.set(false)
                }
            }
        }
    }

    /**
     * @deprecated Use [initialize] instead. This method exists only for
     * backward compatibility with call sites that cannot be migrated immediately.
     */
    @JvmStatic
    fun updateAdsManager(context: Context, initializationStatus: InitializationStatus, alreadyInitialized: Boolean = false) {
        if (appContext == null) appContext = context.applicationContext
        applyInitializationStatus(context, initializationStatus, alreadyInitialized)
        isInitializing.set(false)
    }

    private fun applyInitializationStatus(context: Context, initializationStatus: InitializationStatus?, alreadyInitialized: Boolean = false) {
        try {
            appContext = context.applicationContext
            _status.value = initializationStatus
            val ready = initializationStatus?.adapterStatusMap?.values?.any {
                it.initializationState == AdapterStatus.InitializationState.COMPLETE
            } ?: false
            _isReady.value = ready

            if (!alreadyInitialized && ready) {
                NextGenAds.logEvent("MobileAds_initialize_done")
            }

            if (ready) {
                onAdsReadyAction?.invoke(appContext!!)
            }
        } catch (e: Exception) {
            Log.e("NextGenAdsManager", "applyInitializationStatus failed: ${e.message}", e)
        }
    }

    suspend fun awaitReady(timeout: Duration = 10.seconds): Boolean {
        appContext?.let { initialize(it) }
        if (_isReady.value) return true
        return withTimeoutOrNull(timeout) {
            isReady.first { it }
            true
        } ?: false
    }

    fun refreshStatus(): Boolean {
        val currentStatus = runCatching { MobileAds.getInitializationStatus() }.getOrNull()
        val ready = currentStatus?.adapterStatusMap?.values?.any { it.initializationState == AdapterStatus.InitializationState.COMPLETE } ?: false
        _isReady.value = ready
        _status.value = currentStatus
        return ready
    }

    fun interface OnAdsReadyListener {
        fun onResult(isReady: Boolean)
    }

    @JvmStatic
    fun initializeAndObserve(lifecycleOwner: LifecycleOwner, context: Context, listener: OnAdsReadyListener) {
        initialize(context)
        observeReady(lifecycleOwner, listener)
    }

    /**
     * Convenience overload for ComponentActivity.
     */
    @JvmStatic
    fun initializeAndObserve(activity: ComponentActivity, listener: OnAdsReadyListener) {
        initialize(activity.applicationContext)
        observeReady(activity, listener)
    }

    @JvmStatic
    fun observeReady(lifecycleOwner: LifecycleOwner, listener: OnAdsReadyListener) {
        lifecycleOwner.lifecycleScope.launch {
            lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                isReady.collect { listener.onResult(it) }
            }
        }
    }

    fun trackPaidEventAdValue(adValue: AdValue) {
        paidEventTracker?.invoke(adValue)
    }
}

private fun Context.getGoogleAppId(): String? = runCatching {
    packageManager.getApplicationInfo(packageName, PackageManager.GET_META_DATA).metaData?.getString("com.google.android.gms.ads.APPLICATION_ID")
}.onFailure {
    Log.e("NextGenAdsManager", "Failed to read AdMob App ID: ${it.message}")
}.getOrNull()



