package com.crossplatform.sdk.payments

/**
 * Host-app configuration for Apple Pay.
 *
 * Set this before presenting the checkout. The value must match a Merchant ID
 * in the app's "Apple Pay" capability:
 *
 *     ApplePayConfiguration.shared.merchantIdentifier = "merchant.com.example.app"
 *
 * A merchantIdentifier sent by the BoxPay session takes priority over this one.
 */
object ApplePayConfiguration {
    var merchantIdentifier: String? = null
}
