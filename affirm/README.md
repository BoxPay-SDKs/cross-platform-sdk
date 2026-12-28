# Affirm (optional)

The BoxPay SDK does not install Affirm. Without the steps below, the Affirm express button is
hidden. To offer it, add Affirm's SDK to your own app.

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

1. Add Affirm to your Podfile. 6.0.0 is not on CocoaPods trunk, so use the Git tag:

   ```ruby
   pod 'AffirmSDK', :git => 'https://github.com/Affirm/affirm-merchant-sdk-ios.git', :tag => '6.0.0'
   ```

   If your Podfile does not have `use_frameworks!`, add `:modular_headers => true` to that line.

2. Copy [`ios/BoxPayAffirmExecutor.swift`](ios/BoxPayAffirmExecutor.swift) into your app target.

3. Register it once, before showing the checkout:

   ```swift
   import cross_platform_sdk

   AffirmBridgeRegistry.shared.executor = BoxPayAffirmExecutor()
   ```
