# Affirm (optional)

The BoxPay SDK does not install Affirm. Without the steps below, the Affirm express button is
hidden. To offer it, follow the steps for your platform.

## Android

```kotlin
dependencies {
    implementation("com.affirm:affirm-android-sdk:2.0.36") {
        // Clashes with kotlin-parcelize-runtime
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-android-extensions-runtime")
    }
}
```

Use 2.0.36, the version the BoxPay SDK is built against.

The full checkout (`BoxPayActivity`) needs nothing else. With `BoxPayElementsView`, also call
`BoxPayElementsView.register(this)` in your activity's `onCreate()` before `setContent()`, and
forward `onActivityResult()` to `BoxPayElementsView.handleActivityResult(...)`.

## iOS

1. Add the BoxPay Affirm add-on to your Podfile, next to the BoxPay SDK, and run `pod install`.
   It installs Affirm's SDK too:

   ```ruby
   pod 'CrossPlatformSDK'
   pod 'CrossPlatformSDKAffirm'
   ```

   If your Podfile does not have `use_frameworks!`, also add
   `pod 'AffirmSDK', :modular_headers => true`.

2. Turn it on once, when your app starts:

   ```swift
   import CrossPlatformSDKAffirm

   BoxPayAffirm.enable()
   ```
