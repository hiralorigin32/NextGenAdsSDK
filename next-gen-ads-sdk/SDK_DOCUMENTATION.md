<div align="center">

# 📢 NextGen Ads SDK: Developer Guide

### Setup, every ad request method, and how to load, show and preload each ad type

<table>
  <tr>
    <th>📦 SDK</th>
    <th>🤖 Platform</th>
    <th>🧑‍💻 Language</th>
    <th>🔒 Distribution</th>
  </tr>
  <tr>
    <td align="center"><code>1.0.0-alpha-07</code></td>
    <td align="center"><b>Android 8.0+</b> (API 26)</td>
    <td align="center"><b>Kotlin</b></td>
    <td align="center"><b>Internal</b></td>
  </tr>
</table>

**🎯 Banner &nbsp;·&nbsp; 🎞 Interstitial &nbsp;·&nbsp; 🧩 Native &nbsp;·&nbsp; 🚪 App Open &nbsp;·&nbsp; 🌅 Splash &nbsp;·&nbsp; ⚡ Preload**

Package: `com.ogmediaapps.nextgen.ads`. For a short overview, see `SDK_README.md`.

</div>

---

## 📑 Contents

1. 🔄 [How the SDK works](#-1-how-the-sdk-works)
2. ⚙️ [Setup](#️-2-setup)
3. 🚀 [Initialisation in the Application class](#-3-initialisation-in-the-application-class)
4. 📞 [Callbacks](#-4-callbacks)
5. 🎯 [Banner ads](#-5-banner-ads)
6. 🧩 [Native ads](#-6-native-ads)
7. ⚡ [Preloading banner and native ads](#-7-preloading-banner-and-native-ads)
8. 🎞 [Interstitial ads](#-8-interstitial-ads)
9. 🌅 [Splash ads](#-9-splash-ads)
10. 🚪 [App Open ads](#-10-app-open-ads)
11. 🛡 [GDPR consent](#-11-gdpr-consent)
12. 🔔 [In-app update](#-12-in-app-update)
13. 📚 [Method reference](#-13-method-reference)
14. 🛠 [Common mistakes](#-14-common-mistakes)

---

## 🔄 1. How the SDK works

| Ad type | Entry point | Load and show |
|---------|-------------|---------------|
| Banner | `NextGenAds.showBanner()` | One call loads and shows into a container |
| Native | `NextGenAds.showNative()` | One call loads and shows into a container |
| Banner / Native preload | `NextGenAds.preloadBanner()` / `preloadNative()` | Loads early. The next `show` call uses it |
| Interstitial | `GoogleInterAds.load()` then `show()` | Two steps |
| Splash | `SplashAds.load()` then `show()` | Two steps, with a timeout and fallback format |
| App Open | `AppOpenAds.install()` | Automatic, when the user returns to the app |

Rules that apply to every ad call:

- `NextGenAds.initialize()` must run first. Without it, `showBanner` and `showNative` hide the container and call `onAdHidden`. The preload calls do nothing.
- When there is no internet, `showBanner` and `showNative` hide the container. Preload calls report `onAdFailedToLoad("no_internet", ...)`.
- `isEnabled = false` skips the request and calls `onAdHidden`. Use it with a Remote Config flag.
- Banner and native ads are destroyed together with the activity you pass in.

---

## ⚙️ 2. Setup

The SDK is a JitPack dependency. The sample app uses a version catalog.

`gradle/libs.versions.toml`

```toml
[versions]
googleServices = "4.6.0"
nextgenAds = "1.0.0-alpha-07"

[libraries]
nextgen-ads = { module = "com.github.hiralorigin32:NextGenAdsSDK", version.ref = "nextgenAds" }

[plugins]
google-services = { id = "com.google.gms.google-services", version.ref = "googleServices" }
```

`settings.gradle.kts`

```kotlin
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven { url = uri("https://jitpack.io") }
    }
}
```

Root `build.gradle.kts`

```kotlin
plugins {
    alias(libs.plugins.google.services) apply false
}
```

`app/build.gradle.kts`

```kotlin
plugins {
    alias(libs.plugins.google.services)
}
dependencies {
    implementation(libs.nextgen.ads)
}
```

`AndroidManifest.xml`

```xml
<application android:name=".MainApplication">
    <meta-data
        android:name="com.google.android.gms.ads.APPLICATION_ID"
        android:value="@string/admob_app_id" />
</application>
```

Requirements: Android API 26+ (`minSdk = 26`), `google-services.json` in the app module. The sample app uses Kotlin 2.4, because the SDK is built with Kotlin 2.4 metadata. If your build uses an older Kotlin compiler, add `org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.0` to the root `buildscript` classpath. The SDK manifest already declares `INTERNET` and `ACCESS_NETWORK_STATE`.

---

## 🚀 3. Initialisation in the Application class

Call `NextGenAds.initialize()` once, in `Application.onCreate()`. Do this before any other SDK call.

```kotlin
import com.ogmediaapps.nextgen.ads.NextGenAds
import com.ogmediaapps.nextgen.ads.inter.GoogleInterAds

class MainApplication : Application() {

    override fun onCreate() {
        super.onCreate()

        // 1. Initialise the SDK
        NextGenAds.initialize(
            context = this,
            appId = getString(R.string.admob_app_id),
            moreAppsConfig = MoreAppsConfig(                 // optional
                baseUrl = "https://example.com/api/",
                accountName = "my_account",
                cacheExpiryHours = 24,
            ),
        ) { isSuccess ->
            // Main thread. Ads requested before this are queued and load once it is done.
            Log.d("Ads", "Mobile Ads initialised: $isSuccess")
        }

        // 2. App-wide callback (optional): every interstitial load and show, from any screen
        GoogleInterAds.callback = MyAdCallback("Interstitial")
    }
}
```

App Open ads are not installed here in the sample app. `MainActivity` installs them after the splash screen and Remote Config, so the current ad unit ID is used at once. See [App Open ads](#-10-app-open-ads). You can also call `AppOpenAds.install()` in `Application.onCreate()`.

### `NextGenAds.initialize(context, appId, moreAppsConfig, listener)`

| Parameter | Type | Required | Meaning |
|-----------|------|----------|---------|
| `context` | `Context` | yes | Any context. The SDK keeps the application context |
| `appId` | `String` | yes | AdMob app ID |
| `moreAppsConfig` | `MoreAppsConfig?` | no | Backend for the More Apps card. Can also be set later with `NextGenAds.moreAppsConfig` |
| `listener` | `NextGenAdsInitListener?` | no | Called on the main thread with `isSuccess` |

Notes:

- The call is safe to repeat. After the first call the listener (if given) is called with the current state, and nothing is initialised again.
- Initialisation runs on a background thread. You do not have to wait for the listener before requesting ads.
- Set `NextGenAds.ctaShape = CtaShape.ROUND` or `CtaShape.SQUARE` to change the button shape of native ads and More Apps cards shown from then on.

---

## 📞 4. Callbacks

All ad calls accept a `NextGenAdCallback`. Every method has an empty default, so override only what you need.

```kotlin
class MyAdCallback(private val tag: String) : NextGenAdCallback {
    override fun onAdRequested() { Log.d(tag, "requested") }
    override fun onAdLoaded() { Log.d(tag, "loaded") }
    override fun onAdFailedToLoad(code: String, message: String) { Log.d(tag, "failed $code $message") }
    override fun onAdShowed() { Log.d(tag, "showed") }
    override fun onAdClicked() { Log.d(tag, "clicked") }
    override fun onAdFailedToShow(message: String) { Log.d(tag, "show failed $message") }
    override fun onAdDismissed() { Log.d(tag, "dismissed") }
    override fun onMoreAppsShowed() { Log.d(tag, "more apps shown") }
    override fun onMoreAppsClicked() { Log.d(tag, "more apps clicked") }
    override fun onAdHidden() { Log.d(tag, "hidden") }
}
```

| Method | Called when |
|--------|-------------|
| `onAdRequested` | A request is sent |
| `onAdLoaded` | An ad is loaded |
| `onAdFailedToLoad(code, message)` | The request failed. `code` is the AdMob error code, or `no_internet` |
| `onAdShowed` | The ad is on screen |
| `onAdClicked` | The user clicked the ad |
| `onAdFailedToShow(message)` | A full screen ad could not be shown |
| `onAdDismissed` | A full screen ad was closed |
| `onMoreAppsShowed` / `onMoreAppsClicked` | The More Apps card was shown or clicked |
| `onAdHidden` | Nothing is shown: disabled, offline, not initialised, or skipped |

Interstitial and App Open also have an app-wide `callback` property (`GoogleInterAds.callback`, `AppOpenAds.callback`) that receives events from every screen.

---

## 🎯 5. Banner ads

### `NextGenAds.showBanner(...)`

Loads a banner and shows it inside `container`. A shimmer placeholder is shown while it loads.

```kotlin
NextGenAds.showBanner(
    activity = this,
    container = binding.bannerContainer,
    adUnitId = BANNER_ID,
    type = BannerType.ADAPTIVE,
    isEnabled = true,
    showMoreApp = true,
    onlyShowMoreApp = false,
    callback = MyAdCallback("Banner"),
)
```

| Parameter | Type | Default | Meaning |
|-----------|------|---------|---------|
| `activity` | `ComponentActivity` | required | Owns the ad. The ad is destroyed with it |
| `container` | `ViewGroup` | required | Where the banner is added. Hidden when nothing can be shown |
| `adUnitId` | `String` | required | Banner ad unit ID |
| `type` | `BannerType` | `ADAPTIVE` | Banner size, see below |
| `isEnabled` | `Boolean` | required | `false` hides the container and calls `onAdHidden` |
| `showMoreApp` | `Boolean` | `false` | Show a More Apps card when the ad fails |
| `onlyShowMoreApp` | `Boolean` | `false` | Show only the More Apps card, with no ad request |
| `callback` | `NextGenAdCallback?` | `null` | Events for this call |

| `BannerType` | Size |
|--------------|------|
| `SIMPLE` | Standard banner, 320x50 |
| `ADAPTIVE` | Large anchored adaptive, full screen width |
| `INLINE` | Inline adaptive, up to 250dp high |
| `MEDIUM_RECTANGLE` | 300x250 |
| `COLLAPSIBLE` | Adaptive, collapsible from the bottom |

If a banner was preloaded for the same ad unit ID and `BannerType`, `showBanner` uses it. If that preload is still loading, `showBanner` waits for it.

---

## 🧩 6. Native ads

### `NextGenAds.showNative(...)`

```kotlin
NextGenAds.showNative(
    activity = this,
    container = binding.nativeContainer,
    adUnitId = NATIVE_ID,
    type = NativeType.BIG,
    isEnabled = true,
    showMoreApp = true,
    onlyShowMoreApp = false,
    callback = MyAdCallback("Native"),
    style = NativeStyle.STYLE_1,
)
```

| Parameter | Type | Default | Meaning |
|-----------|------|---------|---------|
| `activity` | `ComponentActivity` | required | Owns the ad |
| `container` | `ViewGroup` | required | Where the ad is added |
| `adUnitId` | `String` | required | Native ad unit ID |
| `type` | `NativeType` | `BIG` | Layout size, see below |
| `isEnabled` | `Boolean` | required | `false` hides the container and calls `onAdHidden` |
| `showMoreApp` | `Boolean` | `false` | More Apps card when the ad fails |
| `onlyShowMoreApp` | `Boolean` | `false` | More Apps card only, no ad request |
| `callback` | `NextGenAdCallback?` | `null` | Events for this call |
| `style` | `NativeStyle` | `STYLE_1` | Layout of the `BIG` type. Small types ignore it |

| `NativeType` | Height |
|--------------|--------|
| `BIG` | 320dp, with a media view |
| `SMALL_130` | 120dp |
| `SMALL_60` | 60dp |

`BIG` has the layouts `STYLE_1` to `STYLE_5`. Pick one per call. To let the user switch, call `showNative` again with another `style`.

```kotlin
// Re-show the same ad slot with another style
styleButton.setOnClickListener {
    NextGenAds.showNative(this, binding.nativeContainer, NATIVE_ID, NativeType.BIG,
        isEnabled = true, style = NativeStyle.STYLE_3)
}
```

A native preload is keyed by ad unit ID only, so any `NativeType` and `style` can use it.

---

## ⚡ 7. Preloading banner and native ads

Preloading loads an ad before its screen opens, so it appears at once. You do not change the `show` call: `showBanner` and `showNative` pick up the preloaded ad automatically.

### `NextGenAds.preloadNative(adUnitId, isEnabled, callback)`

```kotlin
// Home screen: warm up the ad for the next screen
NextGenAds.preloadNative(
    adUnitId = NATIVE_ID,
    isEnabled = true,
    callback = object : NextGenAdCallback {
        override fun onAdLoaded() { /* ready */ }
        override fun onAdFailedToLoad(code: String, message: String) { /* failed */ }
    },
)

// Later, on the next screen: uses the preloaded ad
NextGenAds.showNative(this, container, NATIVE_ID, NativeType.BIG, isEnabled = true)
```

### `NextGenAds.preloadBanner(context, adUnitId, type, isEnabled, callback)`

```kotlin
NextGenAds.preloadBanner(
    context = this,
    adUnitId = BANNER_ID,
    type = BannerType.ADAPTIVE,   // must match the type used in showBanner
    isEnabled = true,
    callback = null,
)

NextGenAds.showBanner(this, container, BANNER_ID, BannerType.ADAPTIVE, isEnabled = true)
```

The banner size depends on the type, so a preload only serves the same ad unit ID **and** `BannerType`.

### `NextGenAds.preloadLaguageNative(bigAdUnitId, smallAdUnitId, showBig, isEnabled, callback)`

A shortcut for a language screen. It preloads the big or the small unit, depending on `showBig`. The method name is spelled `preloadLaguageNative` in the SDK.

```kotlin
NextGenAds.preloadLaguageNative(
    bigAdUnitId = BIG_NATIVE_ID,
    smallAdUnitId = SMALL_NATIVE_ID,
    showBig = true,
    isEnabled = true,
    callback = MyAdCallback("LanguageNativePreload"),
)
```

### `NextGenAds.clearPreloadedNative(adUnitId)` and `clearPreloadedBanner(adUnitId, type)`

Destroys the ad kept by the preloader, so the next show loads a fresh one.

```kotlin
NextGenAds.clearPreloadedNative(NATIVE_ID)
NextGenAds.clearPreloadedBanner(BANNER_ID, BannerType.ADAPTIVE)
```

A preload request that is still loading is not cancelled. When it finishes, its ad is kept as usual.

### Preload rules

| Rule | Detail |
|------|--------|
| Single use | A preloaded ad is shown once. Preload again for the next screen |
| Expiry | 1 hour. An older ad is destroyed and a new request is made |
| Still loading | A `show` call waits for the preload |
| Preload fails | A waiting `show` call sends its own normal request |
| Repeated preload | No second request while one is running. The new callback gets no events. If an ad is already ready, `onAdLoaded` is called at once |
| Disabled | `isEnabled = false` calls `onAdHidden` |
| Offline | `onAdFailedToLoad("no_internet", ...)` |

---

## 🎞 8. Interstitial ads

Interstitial is a two step flow: `load()` first, `show()` later.

### `GoogleInterAds.load(activity, adUnitId, isEnabled, reloadOnDismiss, maxShow, gapBetweenInter, countdownMs, onResult)`

```kotlin
GoogleInterAds.load(
    this,
    INTER_ID,
    isEnabled = true,
    reloadOnDismiss = true,
    maxShow = 10,            // limits for every show() of this ad unit
    gapBetweenInter = 1,
    countdownMs = 3000L,
) { loaded ->
    Log.d("Inter", "loaded = $loaded")
}
```

| Parameter | Type | Meaning |
|-----------|------|---------|
| `activity` | `Activity` | Used to run on the UI thread and check the network |
| `adUnitId` | `String` | Interstitial ad unit ID. Each ID has its own ad and loading state |
| `isEnabled` | `Boolean` | `false` skips loading and shows nothing for this ID |
| `reloadOnDismiss` | `Boolean` | `true` loads the next ad after one closes or fails to show. `false` means you call `load()` again |
| `maxShow` | `Int` | Maximum interstitials per app process. Default 10 |
| `gapBetweenInter` | `Int` | Number of `show` calls skipped between two ads. Default 1 |
| `countdownMs` | `Long` | Cooldown after an ad is closed. Default 3000. `0` turns it off |
| `onResult` | `((Boolean) -> Unit)?` | `true` if an ad is ready, `false` otherwise |

`load()` does nothing and reports through `onResult` when the ad is disabled, offline, `maxShow` is reached, a load is already running, or an ad is already loaded.

### `GoogleInterAds.show(activity, ..., onDismissed)`

```kotlin
// Simple
GoogleInterAds.show(this, from = "button")

// Continue after the ad closes. Runs at once if no ad is shown
GoogleInterAds.show(this, from = "back") { finish() }

// With a callback
GoogleInterAds.show(
    this,
    from = "level_end",
    showCallback = MyAdCallback("Inter"),
    onDismissed = { openNextScreen() },
)
```

`show()` has no `adUnitId` parameter. It shows the ad that `load()` prepared. The limits (`maxShow`, `gapBetweenInter`, `countdownMs`) are also set in `load()`. The sample app passes them there from Remote Config (`AdsConfig.interMaxShow` and so on), and calls `show()` without them.

| Parameter | Default | Meaning |
|-----------|---------|---------|
| `from` | `""` | Label in the logs |
| `showCallback` | `null` | Events for this call, in addition to `GoogleInterAds.callback` |
| `onDismissed` | `null` | Runs when the ad closes, fails to show, or is skipped |

`show()` only shows an ad that is ready. It never starts a load. It is skipped (and `onAdHidden` and `onDismissed` are called) when:

- `load()` was never called, or it was called with `isEnabled = false`
- the device is offline
- `maxShow` is reached
- a cooldown is running, or the gap between ads has not passed
- no ad is ready

Helpers: `isLoaded(adUnitId)`, `isLoading(adUnitId)`, `isShowingAd`, `shownCount()`, `skippedCalls()`, `isCooldownActive()`, `reset()`.

---

## 🌅 9. Splash ads

Start loading as soon as the splash screen opens. Show when your splash work (Remote Config, consent) is finished.

### `SplashAds.load(type, interAdUnitId, openAdUnitId, callback)`

```kotlin
SplashAds.load(
    type = SplashAdType.from(remoteConfigSplashType),   // or SplashAdType.INTER_THEN_OPEN
    interAdUnitId = SPLASH_INTER_ID,
    openAdUnitId = SPLASH_APP_OPEN_ID,
    callback = MyAdCallback("Splash"),
)
```

| `SplashAdType` | String value | Order |
|----------------|--------------|-------|
| `INTER_THEN_OPEN` | `inter_then_open` | Interstitial. If it fails, App Open |
| `OPEN_THEN_INTER` | `open_then_inter` | App Open. If it fails, interstitial |
| `INTER_ONLY` | `inter_only` | Interstitial only |
| `OPEN_ONLY` | `open_only` | App Open only |

Use `SplashAdType.from("inter_only")` to read the value from Remote Config. An unknown value falls back to `INTER_THEN_OPEN`. Each format has an 8 second load timeout (`SplashAds.LOAD_TIMEOUT_MS`).

### `SplashAds.show(activity, onDone)`

```kotlin
SplashAds.show(this) {
    startActivity(Intent(this, MainActivity::class.java))
    finish()
}
```

`onDone` runs when the ad closes, and also when there is nothing to show (offline, all formats failed, timeout). Always continue your navigation from `onDone`. If `show` is called while the ad is still loading, it waits. It is safe to call again from a recreated splash activity.

---

## 🚪 10. App Open ads

App Open ads are shown when the user returns to the app. After `install()` there is nothing else to call.

### `AppOpenAds.install(application, adUnitId, isEnabled, waitForAdUnitId)`

The sample app installs it in `MainActivity`, after the splash screen:

```kotlin
import com.ogmediaapps.nextgen.ads.appopen.AppOpenAds

private fun setupAppOpenAds() {
    AppOpenAds.callback = MyAdCallback("AppOpen")                       // app-wide events
    AppOpenAds.install(application, APP_OPEN_ID, isEnabled = true)
    AppOpenAds.excludeActivity(SplashActivity::class.java, SettingActivity::class.java)  // one or more
}
```

If the ad unit ID comes from Remote Config, wait for it so no request uses a wrong ID:

```kotlin
AppOpenAds.install(this, DEFAULT_APP_OPEN_ID, isEnabled = true, waitForAdUnitId = true)

// When Remote Config has loaded, or failed (use the default ID then)
AppOpenAds.updateAdUnitId(fetchedIdOrDefault)
```

| Need | Code |
|------|------|
| Never show on a screen | `AppOpenAds.excludeActivity(MyActivity::class.java)` |
| Block while a dialog is open | `AppOpenAds.suppress()` then `AppOpenAds.unsuppress()` |
| Skip the next return only | `AppOpenAds.skipAppOpen()` |
| Turn on or off | `AppOpenAds.isEnabled = false` |
| State | `AppOpenAds.isLoaded()`, `AppOpenAds.isShowingAd` |
| App-wide events | `AppOpenAds.callback` |

```kotlin
// Dialog that must not be covered by an App Open ad
dialog.setOnDismissListener { AppOpenAds.unsuppress() }
AppOpenAds.suppress()
dialog.show()

// The app sends the user to another app (share, email, browser)
AppOpenAds.skipAppOpen()
startActivity(shareIntent)
```

App Open is not shown when: the activity is excluded, it is suppressed, there is no internet, an interstitial is on screen, the screen was locked, or the user left through an ad click. A loaded ad expires after 4 hours.

---

## 🛡 11. GDPR consent

Request the consent info early (the sample app does it on the splash screen), then show the form on the next screen if one is ready.

```kotlin
// Splash: request consent info
GDPRConsentManager.init(this).apply {
    setTestDeviceIds(TEST_DEVICE_IDS)                     // optional, for debug
    resetConsentOnRequest = BuildConfig.DEBUG             // optional, asks again on every launch
}.requestGDPRDialog(this)

// Next screen: show the form if one is ready
GDPRConsentManager.init(this).showConsentForm(this)
```

Import: `com.ogmediaapps.nextgen.ads.gdpr.GDPRConsentManager`. Only turn on `resetConsentOnRequest` for debug builds.

---

## 🔔 12. In-app update

```kotlin
// MainActivity: check for an update
InAppUpdateChecker.check(
    this,
    InAppUpdateChecker.InAppUpdateCheck(enabled = true, minVersionCode = 0),
    onDone = { forcedDeclined -> /* true if a forced update was declined */ },
)

// Splash: blocking dialog when the update is forced
val dialog = SplashForceUpdateDialog.show(this, storeUrl)
dialog?.dismiss()   // in onDestroy
```

| Item | Meaning |
|------|---------|
| `enabled` | `false` skips the check |
| `minVersionCode` | Below this version code the update is forced |
| `onDone(forcedDeclined)` | Called when the check ends |

Imports: `com.ogmediaapps.nextgen.ads.splash.InAppUpdateChecker`, `com.ogmediaapps.nextgen.ads.splash.SplashForceUpdateDialog`.

---

## 📚 13. Method reference

| Call | Purpose |
|------|---------|
| `NextGenAds.initialize(context, appId, moreAppsConfig, listener)` | Start the SDK. Once, in `Application.onCreate()` |
| `NextGenAds.showBanner(...)` | Load and show a banner |
| `NextGenAds.showNative(...)` | Load and show a native ad |
| `NextGenAds.preloadBanner(...)` | Load a banner for later |
| `NextGenAds.preloadNative(...)` | Load a native ad for later |
| `NextGenAds.preloadLaguageNative(...)` | Preload the big or small native for the language screen |
| `NextGenAds.clearPreloadedBanner(adUnitId, type)` | Discard a preloaded banner |
| `NextGenAds.clearPreloadedNative(adUnitId)` | Discard a preloaded native ad |
| `NextGenAds.logEvent(name, params)` | Send your own analytics event |
| `NextGenAds.ctaShape` | `ROUND` or `SQUARE` button shape |
| `GoogleInterAds.load(...)` / `show(...)` | Interstitial load and show |
| `SplashAds.load(...)` / `show(...)` | Splash ad load and show |
| `AppOpenAds.install(...)` | Turn on App Open ads |
| `GDPRConsentManager.init(context).requestGDPRDialog(activity)` / `showConsentForm(activity)` | Request consent info, then show the form |
| `InAppUpdateChecker.check(activity, InAppUpdateCheck, onDone)` | Check for an app update |
| `SplashForceUpdateDialog.show(activity, storeUrl)` | Blocking force update dialog |

---

## 🛠 14. Common mistakes

| Problem | Cause and fix |
|---------|---------------|
| Banner or native container stays empty or hidden | `initialize()` was not called, the device is offline, or `isEnabled` is `false`. Check logcat tag `NextGenAds` |
| Preloaded banner is not used | The ad unit ID or `BannerType` differs from the preload |
| Same preloaded ad does not show twice | By design, a preload is used once. Preload again |
| `show()` of an interstitial does nothing | No ad was loaded, the cooldown or gap applies, or `maxShow` is reached |
| Interstitial does not reload | `reloadOnDismiss = false`. Call `load()` again |
| Splash never continues | `onDone` was not used for navigation |
| App Open never shows | An unmatched `suppress()`, an excluded activity, or `isEnabled = false` |
| Clear does not remove the ad | The ad was already taken by a `show` call, or the preload was still loading |

Logcat tags: `NextGenAds` for the ad flow, `NextGenAds-FA` for analytics events.
