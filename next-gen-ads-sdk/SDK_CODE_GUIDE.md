# 📢 NextGen Ads SDK: Code Guide

## ⚙️ 1. Setup

NextGen Ads SDK shows AdMob banner, native, full screen native, interstitial, splash and App Open ads, with preload, More Apps fallback, GDPR consent and in-app update.

`gradle/libs.versions.toml`: keeps the SDK version in one place.

```toml
[versions]
nextgenAds = "1.0.0-alpha-07"

[libraries]
nextgen-ads = { module = "com.github.hiralorigin32:NextGenAdsSDK", version.ref = "nextgenAds" }
```

`settings.gradle.kts`: adds JitPack, the repository the SDK is downloaded from.

```kotlin
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven { url = uri("https://jitpack.io") }
    }
}
```

`app/build.gradle.kts`: adds the SDK to the app. It needs Android 8.0 (API 26) or newer.

```kotlin
android {
    defaultConfig {
        minSdk = 26
    }
}

dependencies {
    implementation(libs.nextgen.ads)
}
```

`AndroidManifest.xml`: gives AdMob your App ID, and registers the Application class that starts the SDK.

```xml
<application android:name=".MainApplication">
    <meta-data
        android:name="com.google.android.gms.ads.APPLICATION_ID"
        android:value="@string/admob_app_id" />
</application>
```

## 🚀 2. Initialisation

Starts the Mobile Ads SDK and the NextGen Ads SDK. Call it once, in `Application.onCreate()`, before any ad call.

```kotlin
class MainApplication : Application() {

    override fun onCreate() {
        super.onCreate()

        // Remote Config (your app's own class, see AdsRemoteConfig in the sample app)
        AdsRemoteConfig.init()

        // Mobile Ads SDK. The App ID is read from the manifest
        NextGenAdsManager.initialize(this)

        NextGenAds.initialize(
            context = this,
            moreAppsConfig = MoreAppsConfig(              // optional
                baseUrl = "https://example.com/api/",
                accountName = "my_account",
                cacheExpiryHours = 24,
            ),
        ) { isSuccess ->
            Log.d("Ads", "Initialised: $isSuccess")
        }
    }
}
```

## 📞 3. Callbacks

Receives the events of an ad call. Every method is optional, so override only what you need.

```kotlin
class MyAdCallback(private val tag: String) : NextGenAdCallback {
    override fun onAdRequested() { Log.d(tag, "requested") }
    override fun onAdLoaded() { Log.d(tag, "loaded") }
    override fun onAdFailedToLoad(code: String, message: String) { Log.d(tag, "failed $code $message") }
    override fun onAdShowed() { Log.d(tag, "showed") }
    override fun onAdClicked() { Log.d(tag, "clicked") }
    override fun onAdPaid(adValue: AdValue) { Log.d(tag, "paid ${adValue.valueMicros} ${adValue.currencyCode}") }
    override fun onAdFailedToShow(message: String) { Log.d(tag, "show failed $message") }
    override fun onAdDismissed() { Log.d(tag, "dismissed") }
    override fun onMoreAppsShowed() { Log.d(tag, "more apps shown") }
    override fun onMoreAppsClicked() { Log.d(tag, "more apps clicked") }
    override fun onAdHidden() { Log.d(tag, "hidden") }
}
```

## 🎯 4. Banner ads

Loads a banner and shows it inside `container`. A shimmer placeholder is shown while it loads.

```kotlin
NextGenAds.showBanner(
    activity = this,
    container = binding.bannerContainer,
    adUnitId = BANNER_ID,
    type = BannerType.ADAPTIVE,   // SIMPLE, ADAPTIVE, INLINE, MEDIUM_RECTANGLE, COLLAPSIBLE
    isEnabled = true,
    showMoreApp = true,
    onlyShowMoreApp = false,
    callback = MyAdCallback("Banner"),
    preloadKey = "Home_banner",   // optional
)
```

## 🧩 5. Native ads

Loads a native ad and shows it inside `container`, in the size and style you pick. A shimmer placeholder is shown while it loads.

```kotlin
NextGenAds.showNative(
    activity = this,
    container = binding.nativeContainer,
    adUnitId = NATIVE_ID,
    type = NativeType.BIG,          // BIG, SMALL_130, SMALL_60, FULL_SCREEN
    isEnabled = true,
    showMoreApp = true,
    onlyShowMoreApp = false,
    callback = MyAdCallback("Native"),
    style = NativeStyle.STYLE_1,    // STYLE_1 to STYLE_6, for BIG only
    preloadKey = "Home_native",     // optional
)
```

## 📱 6. Full screen native ad

Shows a native ad that fills the whole screen. The close button belongs to the app; here it appears 5 seconds after the ad.

```kotlin
NextGenAds.showNative(
    activity = this,
    container = binding.nativeContainer,
    adUnitId = FULL_SCREEN_NATIVE_ID,
    type = NativeType.FULL_SCREEN,
    isEnabled = true,
    callback = object : NextGenAdCallback {
        override fun onAdLoaded() = startCloseCountdown()
        override fun onMoreAppsShowed() = startCloseCountdown()
        override fun onAdHidden() = finish()
    },
)

private var isCountdownStarted = false

private fun startCloseCountdown() {
    if (isCountdownStarted) return
    isCountdownStarted = true
    lifecycleScope.launch {
        delay(5_000L)
        binding.btnClose.isVisible = true
    }
}

binding.btnClose.setOnClickListener { finish() }
```

## ⚡ 7. Preload banner and native ads

Loads an ad before its screen opens, so the `show` call can display it at once.

Use the same `preloadKey` to preload, show and clear.

```kotlin
// Native
NextGenAds.preloadNative(
    adUnitId = NATIVE_ID,
    isEnabled = true,
    callback = MyAdCallback("NativePreload"),
    preloadKey = "Home_native",
)
NextGenAds.showNative(this, binding.nativeContainer, NATIVE_ID, NativeType.BIG,
    isEnabled = true, preloadKey = "Home_native")

// Banner: the type must be the same too
NextGenAds.preloadBanner(
    context = this,
    adUnitId = BANNER_ID,
    type = BannerType.ADAPTIVE,
    isEnabled = true,
    callback = MyAdCallback("BannerPreload"),
    preloadKey = "Home_banner",
)
NextGenAds.showBanner(this, binding.bannerContainer, BANNER_ID, BannerType.ADAPTIVE,
    isEnabled = true, preloadKey = "Home_banner")

// Language screen: preloads the big or the small native ad unit
NextGenAds.preloadLaguageNative(
    bigAdUnitId = BIG_NATIVE_ID,
    smallAdUnitId = SMALL_NATIVE_ID,
    showBig = true,
    isEnabled = true,
)

// Clear
NextGenAds.clearPreloadedNative(NATIVE_ID, preloadKey = "Home_native")
NextGenAds.clearPreloadedBanner(BANNER_ID, BannerType.ADAPTIVE, preloadKey = "Home_banner")
```

## 🎞 8. Interstitial ads

A full screen ad shown between two screens. `load()` it first, then `show()` it when you need it.

```kotlin
GoogleInterAds.load(
    activity = this,
    adUnitId = INTER_ID,
    isEnabled = true,
    reloadOnDismiss = true,
    maxShow = 10,
    gapBetweenInter = 1,
    countdownMs = 3000L,
    preloadKey = "Home_inter",      // optional
) { loaded ->
    Log.d("Inter", "loaded = $loaded")
}

GoogleInterAds.show(
    activity = this,
    from = "button",
    showCallback = MyAdCallback("Inter"),
    preloadKey = "Home_inter",      // the same key as in load()
)

// Continue after the ad closes. Runs at once if no ad is shown
GoogleInterAds.show(this, from = "back", preloadKey = "Home_inter") { finish() }

// App-wide callback
GoogleInterAds.callback = MyAdCallback("Interstitial")

// State
GoogleInterAds.isLoaded(preloadKey = "Home_inter")
GoogleInterAds.isLoading(preloadKey = "Home_inter")
GoogleInterAds.isShowingAd
GoogleInterAds.shownCount()
GoogleInterAds.skippedCalls()
GoogleInterAds.isCooldownActive()
GoogleInterAds.reset()
```

## 🌅 9. Splash ads

A full screen ad on the splash screen. If the first format fails, the other one is tried. `onDone` runs after the ad closes, or at once if there is nothing to show.

```kotlin
SplashAds.load(
    type = SplashAdType.from("inter_then_open"),   // inter_then_open, open_then_inter, inter_only, open_only
    interAdUnitId = SPLASH_INTER_ID,
    openAdUnitId = SPLASH_APP_OPEN_ID,
    callback = MyAdCallback("Splash"),
)

SplashAds.show(this) {
    startActivity(Intent(this, MainActivity::class.java))
    finish()
}
```

## 🚪 10. App Open ads

A full screen ad shown when the user returns to the app. After `install()` it is shown automatically.

```kotlin
AppOpenAds.callback = MyAdCallback("AppOpen")
AppOpenAds.install(application, APP_OPEN_ID, isEnabled = true)
AppOpenAds.excludeActivity(SplashActivity::class.java, SettingActivity::class.java)

// Ad unit ID from Remote Config: wait for it before loading
AppOpenAds.install(application, DEFAULT_APP_OPEN_ID, isEnabled = true, waitForAdUnitId = true)
AppOpenAds.updateAdUnitId(fetchedIdOrDefault)

// Block while a dialog is open
AppOpenAds.suppress()
dialog.setOnDismissListener { AppOpenAds.unsuppress() }
dialog.show()

// Skip the next return only (share, email, browser)
AppOpenAds.skipAppOpen()
startActivity(shareIntent)

AppOpenAds.isEnabled = false
AppOpenAds.isLoaded()
AppOpenAds.isShowingAd
```

## 🛡 11. GDPR consent

Asks users for consent to ads where the law requires it.

```kotlin
// Splash: request the consent info
GDPRConsentManager.init(this).apply {
    setTestDeviceIds(TEST_DEVICE_IDS)              // optional, for debug
    resetConsentOnRequest = BuildConfig.DEBUG      // optional
}.requestGDPRDialog(this)

// Next screen: show the form if one is ready
GDPRConsentManager.init(this).showConsentForm(this)
```

## 🔔 12. In-app update

Checks Google Play for a newer version of the app, and can force the update below a given version code.

```kotlin
InAppUpdateChecker.check(
    this,
    InAppUpdateChecker.InAppUpdateCheck(enabled = true, minVersionCode = 0),
    onDone = { forcedDeclined -> },
)

// Splash: blocking dialog when the update is forced
val dialog = SplashForceUpdateDialog.show(this, storeUrl)
dialog?.dismiss()   // in onDestroy
```
