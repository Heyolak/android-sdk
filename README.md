# Heyolak for Android

Device sign-in, entitlements, offerings, push and analytics for apps that use
[Heyolak](https://docs.heyolak.app).

Kotlin, Android 7+ (API 24) with Google Play, Android TV too.

Not on Maven yet: `./gradlew publishToMavenLocal`, then add `mavenLocal()` and

```kotlin
implementation("app.heyolak:heyolak-android:0.1.0")
```

```kotlin
class MyApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Heyolak.configure(this)
    }
}
```

## The user

```kotlin
Heyolak.shared.identify(user.id)   // after your user signs in
Heyolak.shared.signOut()           // after they sign out
```

Give Play Billing the same id with `setObfuscatedAccountId(user.id)`, or the purchase is not
joined to the user.

## What they own, what you sell

```kotlin
val isPro = Heyolak.shared.entitlements().isActive("pro")
val first = Heyolak.shared.cachedEntitlements          // at once, for the first screen
val ids = Heyolak.shared.offerings().productIds        // ask Play Billing for their prices
```

## Analytics

```kotlin
val analytics = Heyolak.shared.analytics
analytics.screen("Home")
analytics.tap("play", screen = "Home")
analytics.event("login_failed")
analytics.step("create_profile", 2, funnel = "onboarding")
```

Opens are counted for you. To ask the user first, start with
`HeyolakOptions(analyticsEnabled = false)` and set `analytics.isEnabled` to their answer.
`analytics.deleteData()` deletes what the server has about this install.

## Push and your own backend

```kotlin
Heyolak.shared.registerPush(fcmToken)                  // every launch, and in onNewToken
val header = "Bearer ${Heyolak.shared.accessToken()}"
```

## Errors

Calls throw a `HeyolakException`. While you build, `NotConfigured` says what is missing in the
Panel. Google only vouches for apps installed from Play: use internal testing, or turn on
**Allow development**.

## Before the first call works

In the Panel, the app needs an active **Android** platform with Play Integrity on. For debug builds, turn on **Allow
development**.

## Working on it

```sh
./gradlew :heyolak:testReleaseUnitTest   # needs the Android SDK
```

The version is the Git tag, `heyolak/build.gradle.kts` and `Transport.kt`. The Flutter, React
Native and .NET SDKs use this one: [the bridge](https://github.com/heyolak/ios-sdk/blob/main/BRIDGE.md).

## License

[MIT](LICENSE)
