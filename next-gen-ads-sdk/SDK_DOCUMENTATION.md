# NextGen Ads SDK: Developer Guide

Package: `com.ogmediaapps.nextgen.ads`. This guide covers setup, every ad request method, and how to load, show and preload each ad type. For a short overview, see `SDK_README.md`.

## Contents

1. [How the SDK works](#1-how-the-sdk-works)
2. [Setup](#2-setup)
3. [Initialisation in the Application class](#3-initialisation-in-the-application-class)
4. [Callbacks](#4-callbacks)
5. [Banner ads](#5-banner-ads)
6. [Native ads](#6-native-ads)
7. [Preloading banner and native ads](#7-preloading-banner-and-native-ads)
8. [Interstitial ads](#8-interstitial-ads)
9. [Splash ads](#9-splash-ads)
10. [App Open ads](#10-app-open-ads)
11. [Method reference](#11-method-reference)
12. [Common mistakes](#12-common-mistakes)

---

## 1. How the SDK works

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

## 2. Setup

`settings.gradle.kts`

```kotlin
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io")
    }
}
include(":next-gen-ads-sdk")
```

`app/build.gradle.kts`

```kotlin
plugins {
    id("com.google.gms.google-services")
}
dependencies {
    implementation(project(":next-gen-ads-sdk"))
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

Requirements: Android API 26+, `google-services.json` in the app module. The SDK manifest already declares `INTERNET` and `ACCESS_NETWORK_STATE`.

---

## 3. Initialisation in the Application class

Call `NextGenAds.initialize()` once, in `Application.onCreate()`. Do this before any other SDK call.

```kotlin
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
            // Main thread
            Log.d("Ads", "Mobile Ads initialised: $isSuccess")
        }

        // 2. App-wide callbacks (optional)
        GoogleInterAds.callback = MyAdCallback("Interstitial")
        AppOpenAds.callback = MyAdCallback("AppOpen")

        // 3. App Open ads (optional)
        AppOpenAds.install(this, APP_OPEN_ID, isEnabled = true)
        AppOpenAds.excludeActivity(SplashActivity::class.java)
    }
}
```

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

## 4. Callbacks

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

## 5. Banner ads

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

## 6. Native ads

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

## 7. Preloading banner and native ads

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
NextGenAds.preloadLaguageNative(BIG_NATIVE_ID, SMALL_NATIVE_ID, showBig = true)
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

## 8. Interstitial ads

Interstitial is a two step flow: `load()` first, `show()` later.

### `GoogleInterAds.load(activity, adUnitId, isEnabled, reloadOnDismiss, maxShow, gapBetweenInter, countdownMs, onResult)`

```kotlin
GoogleInterAds.load(
    activity = this,
    adUnitId = INTER_ID,
    isEnabled = true,
    reloadOnDismiss = true,
    maxShow = 10,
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
| `maxShow` | `Int` (10) | Maximum interstitials per app process |
| `gapBetweenInter` | `Int` (1) | Number of `show` calls skipped between two ads |
| `countdownMs` | `Long` (3000) | Cooldown after an ad is closed. `0` turns it off |
| `onResult` | `((Boolean) -> Unit)?` | `true` if an ad is ready, `false` otherwise |

`load()` does nothing and reports through `onResult` when the ad is disabled, offline, `maxShow` is reached, a load is already running, or an ad is already loaded.

### `GoogleInterAds.show(activity, ..., onDismissed)`

```kotlin
// Simple
GoogleInterAds.show(this, from = "button")

// Continue after the ad closes. Runs at once if no ad is shown
GoogleInterAds.show(this, from = "back") { finish() }

// Full control
GoogleInterAds.show(
    activity = this,
    from = "level_end",
    showCallback = MyAdCallback("Inter"),
    onDismissed = { openNextScreen() },
)
```

| Parameter | Default | Meaning |
|-----------|---------|---------|
| `from` | `""` | Label in the logs |
| `showCallback` | `null` | Events for this call, in addition to `GoogleInterAds.callback` |
| `onDismissed` | `null` | Runs when the ad closes, fails to show, or is skipped |

`show()` shows the ad of the ad unit ID passed to `load()` last. It only shows an ad that is ready and never starts a load. It is skipped (and `onAdHidden` and `onDismissed` are called) when:

- `load()` was never called, or the ID is disabled
- the device is offline
- `maxShow` is reached
- a cooldown is running, or the gap between ads has not passed
- no ad is ready

Helpers: `isLoaded(adUnitId)`, `isLoading(adUnitId)`, `isShowingAd`, `shownCount()`, `skippedCalls()`, `isCooldownActive()`, `reset()`.

---

## 9. Splash ads

Start loading as soon as the splash screen opens. Show when your splash work (Remote Config, consent) is finished.

### `SplashAds.load(type, interAdUnitId, openAdUnitId, callback)`

```kotlin
SplashAds.load(
    type = SplashAdType.INTER_THEN_OPEN,
    interAdUnitId = INTER_ID,
    openAdUnitId = APP_OPEN_ID,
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

## 10. App Open ads

App Open ads are shown when the user returns to the app. After `install()` there is nothing else to call.

### `AppOpenAds.install(application, adUnitId, isEnabled, waitForAdUnitId)`

```kotlin
AppOpenAds.install(application, APP_OPEN_ID, isEnabled = true)
AppOpenAds.excludeActivity(SplashActivity::class.java)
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
AppOpenAds.suppress()
dialog.setOnDismissListener { AppOpenAds.unsuppress() }
dialog.show()

// The app sends the user to another app (share, email, browser)
AppOpenAds.skipAppOpen()
startActivity(shareIntent)
```

App Open is not shown when: the activity is excluded, it is suppressed, there is no internet, an interstitial is on screen, the screen was locked, or the user left through an ad click. A loaded ad expires after 4 hours.

---

## 11. Method reference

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

---

## 12. Common mistakes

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
