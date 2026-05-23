# GatiFlow Android SDK

Crash reporting, ANR detection, and event analytics for Android apps.

[![JitPack](https://jitpack.io/v/dmsyudha/gatiflow-android.svg)](https://jitpack.io/#dmsyudha/gatiflow-android)
![minSdk 21](https://img.shields.io/badge/minSdk-21-brightgreen)
![Kotlin](https://img.shields.io/badge/language-Kotlin-7F52FF)

---

## Quick Start

### 1 — Add the dependency

**`settings.gradle.kts`** — add JitPack:
```kotlin
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven { url = uri("https://jitpack.io") }  // add this line
    }
}
```

**`app/build.gradle.kts`**:
```kotlin
dependencies {
    implementation("com.github.dmsyudha:gatiflow-android:v1.0.0")
}
```

### 2 — Initialize in `Application.onCreate()`

```kotlin
class MyApp : Application() {
    override fun onCreate() {
        super.onCreate()
        GatiFlow.start(
            app      = this,
            appToken = "mhub_YOUR_APP_TOKEN",
            services = listOf(Crashes::class.java, Analytics::class.java),
        )
    }
}
```

Register your Application class in `AndroidManifest.xml` if you haven't already:
```xml
<application android:name=".MyApp" ...>
```

That's it — crash reports and analytics will start flowing immediately.

---

## Keep your token out of git

`local.properties` is already in `.gitignore`, so it's the safest place for secrets.

**`local.properties`**:
```properties
gatiflow.appToken=mhub_YOUR_APP_TOKEN
```

**`app/build.gradle.kts`** — inject it into `BuildConfig` with two extra lines:
```kotlin
android {
    buildFeatures { buildConfig = true }
    defaultConfig {
        // read from local.properties and expose as BuildConfig.GATIFLOW_TOKEN
        val token = properties["gatiflow.appToken"] as String? ?: ""
        buildConfigField("String", "GATIFLOW_TOKEN", "\"$token\"")
    }
}
```

Then use it in your Application class:
```kotlin
GatiFlow.start(this, BuildConfig.GATIFLOW_TOKEN, listOf(Crashes::class.java, Analytics::class.java))
```

### Different tokens per environment

```properties
# local.properties
gatiflow.appToken.debug=mhub_STAGING_TOKEN
gatiflow.appToken.release=mhub_PRODUCTION_TOKEN
```

```kotlin
buildTypes {
    debug   { buildConfigField("String", "GATIFLOW_TOKEN", "\"${properties["gatiflow.appToken.debug"]}\"") }
    release { buildConfigField("String", "GATIFLOW_TOKEN", "\"${properties["gatiflow.appToken.release"]}\"") }
}
```

---

## Crash Reporting

Unhandled exceptions and ANRs are captured automatically. For handled errors:

```kotlin
try {
    riskyOperation()
} catch (e: Exception) {
    GatiFlow.crashes?.trackError(e, metadata = mapOf(
        "screen" to "CheckoutScreen",
        "userId" to currentUser.id,
    ))
}

// Opt out (e.g. based on user consent)
GatiFlow.crashes?.setEnabled(false)
```

---

## Analytics

```kotlin
GatiFlow.analytics?.trackEvent("screen_view")

GatiFlow.analytics?.trackEvent("purchase_completed", mapOf(
    "product_id" to "prod_abc123",
    "price"      to 9.99,
    "currency"   to "USD",
))

// Force-flush before logout / app exit
GatiFlow.analytics?.flush()
```

---

## User Identity

```kotlin
GatiFlow.setUserId(currentUser.id)  // call after login
GatiFlow.setUserId(null)            // call on logout
```

---

## Advanced Configuration

```kotlin
val config = Config.Builder(appToken = BuildConfig.GATIFLOW_TOKEN)
    .baseUrl("https://your-self-hosted.com")  // default: https://app.gatiflow.dev
    .debugLogging(BuildConfig.DEBUG)          // verbose Logcat output
    .maxCrashQueueSize(100)                   // offline crash queue (default: 50)
    .maxEventBatchSize(200)                   // events per batch (default: 100)
    .flushIntervalMs(15_000)                  // flush interval ms (default: 30 000)
    .anrTimeoutMs(3_000)                      // ANR threshold ms (default: 5 000)
    .build()

GatiFlow.start(this, config, listOf(Crashes::class.java, Analytics::class.java))
```

---

## API Reference

| Method | Description |
|--------|-------------|
| `GatiFlow.start(app, appToken, services)` | Initialize with explicit token |
| `GatiFlow.start(app, config, services)` | Initialize with full Config object |
| `GatiFlow.setUserId(id)` | Attach user identity (`null` to clear) |
| `GatiFlow.crashes` | Access the Crashes service |
| `GatiFlow.analytics` | Access the Analytics service |
| `GatiFlow.stop()` | Stop all services |
| `Crashes.trackError(t, metadata?)` | Report a handled exception |
| `Crashes.setEnabled(bool)` | Enable / disable crash reporting |
| `Analytics.trackEvent(name, props?)` | Record a custom event |
| `Analytics.flush()` | Force-flush the event queue |
| `Analytics.setEnabled(bool)` | Enable / disable analytics |

---

## Requirements

- minSdk **21** (Android 5.0+)
- Kotlin **1.8+** or Java 8+
- `INTERNET` permission (auto-merged via manifest merger)
