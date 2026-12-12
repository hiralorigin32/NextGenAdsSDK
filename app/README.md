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

This folder is the **demo app** (`com.ogmediaapps.nextgen.ads.sample`) that shows the full integration.

</div>

---

## 🔄 How the Demo Works

```
MainApplication.onCreate
  │
  ├─ ThemePreferences.applySaved(this)
  ├─ AdsRemoteConfig.init()                 Firebase Remote Config → AdsConfig
  ├─ NextGenAds.initialize(...)             AdMob App ID + More Apps config
  ├─ AppOpenAds.install(...)                excludes Splash and Settings
  └─ OGEventBoxLog ... install(this)        Event Log box (debug only)
  │
  ▼
SplashActivity   GDPR request + language native preload (first launch) → splash ad
  ▼
LanguageActivity (first launch)             consent form + native ad
  ▼
MainActivity     interstitial load, exit dialog, notification permission, in‑app update
  ├─ Native Ads        → preload + Big / Small 130 / Small 60
  ├─ Banner Ads        → preload + 5 banner types
  ├─ Interstitial Ads  → on button click and on back
  ├─ Event Log box
  └─ Settings          → language, theme, rate us / feedback
```

The SDK loads and shows the ads. The app decides the ad unit IDs, the on/off switches and where each ad appears.

---

## 📋 Requirements

| Requirement    | Version    |
|----------------|------------|
| Android        | API 26+    |
| Compile SDK    | 37         |
| Android Gradle Plugin | 9.5.3 |
| Gradle         | 9.6.0      |
| Kotlin         | 2.4.0      |
| Java target    | 11         |
| Google Mobile Ads Next‑Gen SDK | 1.7.0 |
| View Binding   | Used by all demo screens |
| Firebase       | `google-services.json` in the app module |

---

## ▶️ Run the Demo

```bash
git clone https://github.com/hiralorigin32/NextGenAdsSDK.git
cd NextGenAdsSDK
./gradlew :app:installDebug
```

The demo uses the SDK module directly (`implementation(project(":next-gen-ads-sdk"))`) and ships with **Google's public test ad unit IDs**.

---

## 📱 Demo Screens

| Screen        | What to try |
|---------------|-------------|
| Splash        | Splash ad (interstitial / App Open) with a progress bar |
| Language      | Language list with a native ad, shown on the first launch |
| Main          | Opens the demo screens. Back shows the exit dialog |
| Native Ads    | **Preload Ads**, then Big Native, Small Native 130 or Small Native 60 |
| Banner Ads    | **Preload Ads** (Adaptive), then Simple, Adaptive, Inline, Medium Rectangle or Collapsible |
| Interstitial  | Show on button click and on back |
| Exit dialog   | Bottom sheet with a native ad. App Open is suppressed while it is open |
| Settings      | Language, theme (system / light / dark), Rate Us |
| Rate Us       | 4–5 stars opens Play Store, 1–3 stars opens the Feedback screen |
| Feedback      | Sends an email. The App Open ad is skipped when you return |

### ⚡ Try preloading

1. Open **Native Ads** or **Banner Ads** and tap **Preload Ads**.
2. The button shows a spinner while loading, then a toast with the result.
3. Open an ad screen. Logcat shows `Using preloaded native ad` or `Using preloaded banner ad`.

- A preloaded ad is used once and expires after 1 hour.
- All three native layouts share one ad unit ID, so the first one you open takes the preloaded ad.
- A banner preload only serves the **same type** it was loaded for. The demo preloads `ADAPTIVE`.

---

## 🚀 Integration

### 1 · Add the module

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
dependencies {
    implementation(project(":next-gen-ads-sdk"))
}
```

Also apply the `com.google.gms.google-services` plugin and add your `google-services.json`.

### 2 · Manifest

```xml
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />

<application>
    <meta-data
        android:name="com.google.android.gms.ads.APPLICATION_ID"
        android:value="@string/admob_app_id" />
</application>
```

### 3 · Initialise

```kotlin
class MainApplication : Application() {

    override fun onCreate() {
        super.onCreate()

        NextGenAds.initialize(this, getString(R.string.admob_app_id), AdsConfig.moreAppsConfig()) { isSuccess ->
            // Main thread
        }

        AppOpenAds.install(this, AdsConfig.APP_OPEN_AD_UNIT_ID, AdsConfig.isAppOpenEnabled)
        AppOpenAds.excludeActivity(SplashActivity::class.java, SettingActivity::class.java)
    }
}
```

### 4 · Banner

```kotlin
// Optional: load before the screen opens
NextGenAds.preloadBanner(context, adUnitId, BannerType.ADAPTIVE)

NextGenAds.showBanner(
    activity = this,
    container = binding.bannerContainer,
    adUnitId = adUnitId,
    type = BannerType.ADAPTIVE,
    isEnabled = true,
    showMoreApp = true,
)
```

Types: `SIMPLE`, `ADAPTIVE`, `INLINE`, `MEDIUM_RECTANGLE`, `COLLAPSIBLE`.

### 5 · Native

```kotlin
// Optional: load before the screen opens
NextGenAds.preloadNative(adUnitId)

NextGenAds.showNative(
    activity = this,
    container = binding.nativeContainer,
    adUnitId = adUnitId,
    type = NativeType.BIG,
    isEnabled = true,
    showMoreApp = true,
)
```

Types: `BIG`, `SMALL_130`, `SMALL_60`.

For the language screen, `NextGenAds.preloadLaguageNative(bigAdUnitId, smallAdUnitId, showBig)` preloads the big or small unit.

### 6 · Interstitial

```kotlin
// reloadOnDismiss = false: do not load the next ad when one closes
GoogleInterAds.load(this, adUnitId, isEnabled = true, reloadOnDismiss = true, maxShow = 10, gapBetweenInter = 1, countdownMs = 3000L)

GoogleInterAds.show(this, from = "button")

// On back: show the ad, then close the screen
GoogleInterAds.show(this, from = "back") { finish() }
```

| `load()` option   | Default | Meaning |
|-------------------|---------|---------|
| `maxShow`         | 10      | Maximum interstitials per app process |
| `gapBetweenInter` | 1       | Show calls skipped between two ads |
| `countdownMs`     | 3000    | Cooldown after an ad is closed |

### 7 · Splash ad

```kotlin
SplashAds.load(SplashAdType.INTER_THEN_OPEN, interAdUnitId, openAdUnitId)

// When your splash is finished
SplashAds.show(this) { openNextScreen() }
```

Types: `INTER_THEN_OPEN`, `OPEN_THEN_INTER`, `INTER_ONLY`, `OPEN_ONLY`.

### 8 · App Open ad

Shown when the user returns to the app.

| Need | Code |
|------|------|
| Never show on a screen | `AppOpenAds.excludeActivity(MyActivity::class.java)` |
| Block while a dialog is open | `AppOpenAds.suppress()` and `AppOpenAds.unsuppress()` on dismiss |
| Skip the next return only (email, share, browser) | `AppOpenAds.skipAppOpen()` |
| Turn off | `AppOpenAds.isEnabled = false` |

```kotlin
dialog.setOnDismissListener { AppOpenAds.unsuppress() }
AppOpenAds.suppress()
dialog.show()
```

Every `suppress()` needs one `unsuppress()`.

### 9 · GDPR consent

```kotlin
// Splash: request consent info
GDPRConsentManager.init(this).requestGDPRDialog(this)

// Next screen: show the form if one is ready
GDPRConsentManager.init(this).showConsentForm(this)
```

### 10 · In‑app update

```kotlin
InAppUpdateChecker.check(
    this,
    InAppUpdateChecker.InAppUpdateCheck(enabled = true, minVersionCode = 0),
    onDone = { forcedDeclined -> },
)
```

`SplashForceUpdateDialog.show(activity, storeUrl)` shows a blocking update dialog.

### 11 · Callbacks and analytics

Pass a `NextGenAdCallback` to any load or show call. Override only what you need:

`onAdRequested`, `onAdLoaded`, `onAdFailedToLoad`, `onAdShowed`, `onAdClicked`, `onAdFailedToShow`, `onAdDismissed`, `onMoreAppsShowed`, `onMoreAppsClicked`, `onAdHidden`.

```kotlin
NextGenAds.logEvent("settings_opened")
```

---

## ☁️ Remote Config Keys (demo)

`AdsRemoteConfig` reads these keys into `AdsConfig`. A missing key keeps the default.

| Key | Default | Controls |
|-----|---------|----------|
| `showBanner` | `true` | Banner ads |
| `showNative` | `true` | Native demo ads |
| `showLanguageNative` | `true` | Language screen native |
| `showExitNative` | `true` | Exit dialog native |
| `showBigNativeLanguage` | `yes` | Big or small native on the language screen |
| `showSplashAd` | `true` | Splash ad |
| `splash_ad` | `inter_then_open` | Splash ad order |
| `isInterAdsEnabled` | `true` | Interstitial |
| `interMaxShow` | `10` | Interstitial limit |
| `interGapBetweenInter` | `1` | Calls skipped between interstitials |
| `interCountdownMs` | `3000` | Cooldown (ms) after an interstitial is closed |
| `isAppOpenEnabled` | `true` | App Open ad |
| `updateCheckEnabled` | `true` | In‑app update check |
| `updateMinVersionCode` | `0` | Below this version the update is forced |
| `forceUpdate` | `false` | Force update dialog on splash |
| `appUpdateURL` | Play Store base URL | Link used by the force update dialog |

---

## 📁 Demo App Structure

```
app/src/main/java/com/ogmediaapps/nextgen/ads/sample/
├── MainApplication.kt     SDK initialisation
├── splash/                SplashActivity
├── language/              LanguageActivity, LanguageAdapter, NextGenLanguage
├── main/                  MainActivity
├── banner/                BannerActivity, ShowBannerActivity
├── nativeads/             NativeActivity, ShowNativeActivity, ExitDialog
├── inter/                 InterActivity
├── settings/              SettingActivity, RateDialog, FeedbackActivity, ThemePreferences
├── service/               FirebaseMSGService (push notifications)
└── common/                BaseActivity, AdCallback, config/ (AdsConfig, AdsRemoteConfig)
```

---

## ✅ Pre‑Launch Checklist

- [ ] Real AdMob App ID in `admob_app_id`
- [ ] Production ad unit IDs in `AdsConfig`, no test IDs left
- [ ] Your own `google-services.json`
- [ ] Your own More Apps URL and account name (`moreAppUrl`, `moreAccountName`)
- [ ] Review `usesCleartextTraffic` and the network security config. The demo More Apps URL uses plain `http`
- [ ] `feedback_email` filled in (it is empty in the demo)
- [ ] `TEST_DEVICE_IDS` and GDPR debug settings checked (`debugGeographyEea` is `true` by default)
- [ ] Tested on a real device with a release build

---

## 🛠 Troubleshooting

| 🚨 Issue | 🔎 Check |
|----------|----------|
| Ads not loading | Internet, ad unit ID, and that `NextGenAds.initialize()` ran |
| Preloaded banner not used | The banner type and ad unit ID must match the preload |
| App Open never shows | A `suppress()` without `unsuppress()`, an excluded screen, or `isAppOpenEnabled` off |
| Interstitial skipped | Logcat tag `NextGenAds` shows the reason (gap, cooldown, limit, not ready) |
| Remote Config change not visible | Release builds fetch at most once per hour |

---

## ❓ Support

For version updates, issues, or integration help: **contact your TL / PM.**

---

## 📄 License

Internal SDK — not for public distribution.
