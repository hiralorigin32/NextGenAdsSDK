<div align="center">

# 📢 NextGen Ads SDK

### One SDK for Banner, Interstitial, Native, App Open and Splash ads

<table>
  <tr>
    <th>📦 SDK</th>
    <th>🤖 Platform</th>
    <th>🧑‍💻 Language</th>
    <th>🔒 Distribution</th>
  </tr>
  <tr>
    <td align="center"><code>1.0.0-alpha-02</code></td>
    <td align="center"><b>Android 8.0+</b> (API 26)</td>
    <td align="center"><b>Kotlin</b></td>
    <td align="center"><b>Internal</b></td>
  </tr>
</table>

**🎯 Banner &nbsp;·&nbsp; 🎞 Interstitial &nbsp;·&nbsp; 🧩 Native &nbsp;·&nbsp; 🚪 App Open &nbsp;·&nbsp; 🌅 Splash &nbsp;·&nbsp; ⚡ Preload &nbsp;·&nbsp; 🛡 GDPR &nbsp;·&nbsp; 🔄 In‑app Update**

An Android library on top of the Google Mobile Ads **Next‑Gen SDK** that loads and shows AdMob ads, with a shimmer placeholder and an optional **More Apps** fallback.

Package: `com.ogmediaapps.nextgen.ads`

</div>

---

## 📚 Contents

1. [Requirements](#-requirements)
2. [Installation](#-installation)
3. [Initialisation](#-initialisation)
4. [Banner ads](#-banner-ads)
5. [Native ads](#-native-ads)
6. [Preloading](#-preloading)
7. [Interstitial ads](#-interstitial-ads)
8. [Splash ads](#-splash-ads)
9. [App Open ads](#-app-open-ads)
10. [GDPR consent](#-gdpr-consent)
11. [In‑app update](#-in-app-update)
12. [More Apps](#-more-apps)
13. [Callbacks](#-callbacks)
14. [Analytics and logs](#-analytics-and-logs)
15. [Styling](#-styling)
16. [Publishing](#-publishing)
17. [Troubleshooting](#-troubleshooting)

---

## 📋 Requirements

| Requirement | Version |
|-------------|---------|
| Android | API 26+ |
| Compile SDK | 37 |
| Java target | 11 |
| Google Mobile Ads Next‑Gen SDK | 1.7.0 |
| Firebase | `google-services.json` in the app (Analytics) |

---

## 📦 Installation

`settings.gradle.kts`:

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

`app/build.gradle.kts`:

```kotlin
plugins {
    id("com.google.gms.google-services")
}

dependencies {
    implementation(project(":next-gen-ads-sdk"))
}
```

`AndroidManifest.xml`:

```xml
<application>
    <meta-data
        android:name="com.google.android.gms.ads.APPLICATION_ID"
        android:value="@string/admob_app_id" />
</application>
```

The SDK manifest already declares `INTERNET` and `ACCESS_NETWORK_STATE`.

---

## 🚀 Initialisation

Call once in `Application.onCreate()`.

```kotlin
NextGenAds.initialize(
    context = this,
    appId = getString(R.string.admob_app_id),
    moreAppsConfig = MoreAppsConfig(baseUrl = MORE_APPS_URL, accountName = ACCOUNT_NAME), // optional
) { isSuccess ->
    // Main thread
}
```

Call `initialize()` before any banner or native call. Without it, show calls hide the container and preload calls do nothing.

---

## 🎯 Banner ads

```kotlin
NextGenAds.showBanner(
    activity = this,
    container = binding.bannerContainer,
    adUnitId = adUnitId,
    type = BannerType.ADAPTIVE,
    isEnabled = true,
    showMoreApp = true,       // More Apps card if the ad fails
    onlyShowMoreApp = false,  // More Apps card only, no ad request
    callback = null,
)
```

| `BannerType` | Size |
|--------------|------|
| `SIMPLE` | Standard banner (320×50) |
| `ADAPTIVE` | Large anchored adaptive, screen width (default) |
| `INLINE` | Inline adaptive, up to 250dp high |
| `MEDIUM_RECTANGLE` | 300×250 |
| `COLLAPSIBLE` | Adaptive, collapsible from the bottom |

A shimmer is shown while loading. If nothing can be shown, the container is hidden. The ad is destroyed with the activity.

---

## 🧩 Native ads

```kotlin
NextGenAds.showNative(
    activity = this,
    container = binding.nativeContainer,
    adUnitId = adUnitId,
    type = NativeType.BIG,
    isEnabled = true,
    showMoreApp = true,
    onlyShowMoreApp = false,
    callback = null,
    style = NativeStyle.STYLE_1,
)
```

| `NativeType` | Height |
|--------------|--------|
| `BIG` | 320dp, with media view (default) |
| `SMALL_130` | 120dp |
| `SMALL_60` | 60dp |

`BIG` has five layouts, `NativeStyle.STYLE_1` to `STYLE_5` (default `STYLE_5`), from `nextgen_native_ad_view_1.xml` to `nextgen_native_ad_view_5.xml`. The small types ignore `style`.

---

## ⚡ Preloading

Load an ad before its screen opens. `showBanner()` and `showNative()` use it automatically.

```kotlin
NextGenAds.preloadNative(adUnitId, isEnabled = true, callback = null)

NextGenAds.preloadBanner(context, adUnitId, BannerType.ADAPTIVE, isEnabled = true, callback = null)

// Language screen: preloads the big or the small unit
NextGenAds.preloadLaguageNative(bigAdUnitId, smallAdUnitId, showBig = true)
```

| Rule | Detail |
|------|--------|
| Single use | A preloaded ad is shown once |
| Expiry | 1 hour |
| Native key | Ad unit ID. Any `NativeType` can use it |
| Banner key | Ad unit ID **and** `BannerType` |
| Still loading | The show call waits for the preload |
| Preload fails | A waiting show call sends a normal request |
| Clear | `NextGenAds.clearPreloadedNative(adUnitId)` and `NextGenAds.clearPreloadedBanner(adUnitId, type)` destroy the preloaded ad. A request still loading is not cancelled |
| Repeated call | While a load is running, no second request is made and the new callback gets no events. If an ad is already ready, `onAdLoaded` is called at once |
| Disabled | `isEnabled = false` calls `onAdHidden` |

---

## 🎞 Interstitial ads

```kotlin
// reloadOnDismiss (required): true loads the next ad when one closes, false does not
GoogleInterAds.load(this, adUnitId, isEnabled = true, reloadOnDismiss = true, maxShow = 10, gapBetweenInter = 1, countdownMs = 3000L) { loaded -> }

GoogleInterAds.show(this, from = "button")

// Runs after the ad closes, or at once if no ad is shown
GoogleInterAds.show(this, from = "back") { finish() }
```

| `load()` option | Default | Meaning |
|-----------------|---------|---------|
| `maxShow` | 10 | Maximum interstitials per app process |
| `gapBetweenInter` | 1 | Show calls skipped between two ads |
| `countdownMs` | 3000 | Cooldown after an ad is closed |

| `show()` option | Default | Meaning |
|-----------------|---------|---------|
| `from` | `""` | Label used in logs |
| `showCallback` | `null` | Callback for this call |

`show()` only shows a ready ad. If none is ready, it does not start a load. With `reloadOnDismiss = true` the next ad is loaded after one closes or fails to show; with `false`, call `load()` again yourself.

Helpers: `isLoaded()`, `isLoading()`, `isShowingAd`, `shownCount()`, `skippedCalls()`, `isCooldownActive()`, `reset()`, and `GoogleInterAds.callback` for app‑wide events.

---

## 🌅 Splash ads

```kotlin
SplashAds.load(SplashAdType.INTER_THEN_OPEN, interAdUnitId, openAdUnitId, callback = null)

// When the splash is finished
SplashAds.show(this) { openNextScreen() }
```

| `SplashAdType` | String value | Order |
|----------------|--------------|-------|
| `INTER_THEN_OPEN` | `inter_then_open` | Interstitial, then App Open if it fails |
| `OPEN_THEN_INTER` | `open_then_inter` | App Open, then interstitial |
| `INTER_ONLY` | `inter_only` | Interstitial only |
| `OPEN_ONLY` | `open_only` | App Open only |

`SplashAdType.from(value)` reads the string value, and falls back to `INTER_THEN_OPEN`. Each format has an 8 second load timeout. `onDone` is always the place to continue navigation.

---

## 🚪 App Open ads

Shown when the user returns to the app.

```kotlin
AppOpenAds.install(application, adUnitId, isEnabled = true)
AppOpenAds.excludeActivity(SplashActivity::class.java)
```

| Need | Code |
|------|------|
| Never show on a screen | `AppOpenAds.excludeActivity(MyActivity::class.java)` |
| Block while a dialog is open | `AppOpenAds.suppress()` / `AppOpenAds.unsuppress()` |
| Skip the next return only (email, share, browser) | `AppOpenAds.skipAppOpen()` |
| Turn on or off | `AppOpenAds.isEnabled` |
| State | `AppOpenAds.isLoaded()`, `AppOpenAds.isShowingAd` |
| Events | `AppOpenAds.callback` |

```kotlin
dialog.setOnDismissListener { AppOpenAds.unsuppress() }
AppOpenAds.suppress()
dialog.show()
```

- Every `suppress()` needs one `unsuppress()`.
- A skipped return is not shown later.
- It is also skipped when there is no internet, when an interstitial is showing, or when the user left through an ad click.
- A loaded ad expires after 4 hours.

---

## 🛡 GDPR consent

Uses Google's User Messaging Platform.

```kotlin
val consent = GDPRConsentManager.init(this)

// Request consent info and load the form
consent.requestGDPRDialog(this) { /* form is ready */ }

// Show the form if one is ready
consent.showConsentForm(this) { formError -> }

// Settings screen
if (consent.isPrivacyOptionsRequired) {
    consent.showPrivacyOptionsForm(this) { formError -> }
}
```

State: `canRequestAds`, `isConsentRequired`, `isConsentFormAvailable`, `isPrivacyOptionsRequired`.

Testing:

```kotlin
consent.setTestDeviceIds("YOUR_HASHED_DEVICE_ID")
consent.debugGeographyEea = true        // default; applies only when test device IDs are set
consent.resetConsentOnRequest = true    // debug builds only
```

App Open ads are suppressed while a consent form is open.

---

## 🔄 In‑app update

```kotlin
InAppUpdateChecker.check(
    activity = this,
    config = InAppUpdateChecker.InAppUpdateCheck(enabled = true, minVersionCode = 0),
    onPrompt = { },
    onDone = { forcedDeclined -> },
)
```

If the installed version code is below `minVersionCode`, the update is **immediate**. Otherwise it is **flexible**.

`SplashForceUpdateDialog.show(activity, storeUrl)` shows a dialog that cannot be dismissed, with an update button.

---

## 📱 More Apps

A card for your own apps, shown when an ad fails (`showMoreApp`) or instead of an ad (`onlyShowMoreApp`).

Pass `MoreAppsConfig(baseUrl, accountName, cacheExpiryHours = 24)` to `initialize()`, or set `NextGenAds.moreAppsConfig` later.

```kotlin
// After NextGenAds.initialize()
NextGenMoreAppsManager.setMoreAppsFallback(
    listOf(MoreAppsApp(packageName = "com.example.app", title = "My App", ctaText = "Install", storeUrl = STORE_URL)),
)

val apps = NextGenMoreAppsManager.observeMoreApps() // StateFlow<List<MoreAppsApp>>
```

---

## 🔔 Callbacks

Implement `NextGenAdCallback` and override only what you need.

| Method | When |
|--------|------|
| `onAdRequested` | A request is sent |
| `onAdLoaded` | The ad is loaded |
| `onAdFailedToLoad(code, message)` | The request failed |
| `onAdShowed` | The ad was shown |
| `onAdClicked` | The ad was clicked |
| `onAdFailedToShow(message)` | A full screen ad could not be shown |
| `onAdDismissed` | A full screen ad was closed |
| `onMoreAppsShowed` | The More Apps card was shown |
| `onMoreAppsClicked` | The More Apps card was clicked |
| `onAdHidden` | Disabled, skipped or nothing to show |

---

## 📊 Analytics and logs

Ad events are sent to Firebase Analytics and the Event Box log, named `<placement>_<event>`.

| Placement | Source |
|-----------|--------|
| `banner_<type>`, `banner_preload` | Banner |
| `native_<type>`, `native_preload` | Native |
| `inter` | Interstitial |
| `app_open` | App Open |
| `splash_inter`, `splash_open` | Splash |

Events: `requested`, `loaded`, `failed`, `showed`, `show_failed`, `clicked`, `more_showed`, `more_clicked`.

Send your own event:

```kotlin
NextGenAds.logEvent("settings_opened", Bundle())
```

Logcat tags: `NextGenAds` (ad flow) and `NextGenAds-FA` (analytics events).

---

## 🎨 Styling

Override these resources in your app to change the ad look.

| Resource | Used for |
|----------|----------|
| `@color/nextgen_ad_background_color` | Ad background |
| `@color/nextgen_ad_textColor` | Ad text |
| `@color/nextgen_ad_cta_background_color`, `nextgen_ad_cta_textColor` | Button |
| `@color/nextgen_ad_badge_background_color`, `nextgen_ad_badge_text_color` | "Ad" badge |
| `@color/next_gen_ads_shimmer_base`, `next_gen_ads_shimmer_highlight` | Shimmer |
| `@color/nextgen_ad_divider_color` | Line above native ads |
| `@dimen/nextgen_ad_divider_height` | Height of that line (1dp, `0dp` removes it) |
| `@color/nextgen_dialog_background_color` | Update dialog |
| `@dimen/nextgen_ad_corner_radius`, `nextgen_ad_cta_corner_radius`, `nextgen_ad_badge_corner_radius` | Corners |
| `@string/nextgen_native_ad_badge_text`, `nextgen_more_apps_cta`, `nextgen_update_now`, `update_msg` | Text |

Fonts, set in your app theme:

```xml
<item name="nextgenAdFontMedium">@font/poppins_medium</item>
<item name="nextgenAdFontRegular">@font/poppins_regular</item>
```

---

## 🚢 Publishing

The version is `libVersion` in `next-gen-ads-sdk/build.gradle.kts`.

| Field | Value |
|-------|-------|
| groupId | `com.github.hiralorigin32` |
| artifactId | `next-gen-ads` |

```bash
./gradlew :next-gen-ads-sdk:publishToMavenLocal
```

---

## 🛠 Troubleshooting

| 🚨 Issue | 🔎 Check |
|----------|----------|
| Ads not loading | Internet, ad unit ID, and that `initialize()` ran |
| Preloaded banner not used | Ad unit ID and `BannerType` must match the preload |
| App Open never shows | A `suppress()` without `unsuppress()`, an excluded screen, or `isEnabled = false` |
| Interstitial skipped | Logcat tag `NextGenAds` shows the reason |
| More Apps card missing | `showMoreApp` is true, and the API or fallback list returns apps |
| Consent form not shown | Consent may not be required. Use test device IDs to force the EEA flow |

---

## ❓ Support

For version updates, issues, or integration help: **contact your TL / PM.**

---

## 📄 License

Internal SDK — not for public distribution.
