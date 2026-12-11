package com.crossplatform.sdk.payments

/**
 * Host-app configuration for Apple Pay.
 *
 * Set this before presenting the checkout. The value must match a Merchant ID
 * in the app's "Apple Pay" capability:
 *
 *     ApplePayConfiguration.shared.merchantIdentifier = "merchant.com.example.app"
 *
 * Alternatively, add the string key `BoxPayApplePayMerchantIdentifier` to the app's Info.plist.
 *
 * Priority: the BoxPay session, then this property, then Info.plist. With none of them set,
 * Apple Pay does not open and the shopper is asked to choose another method.
 */
object ApplePayConfiguration {
    var merchantIdentifier: String? = null
}
