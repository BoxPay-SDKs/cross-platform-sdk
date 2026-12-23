package com.crossplatform.sdk.domain.model

internal enum class PaymentMethodTab(val displayName: String) {
    UPI("UPI"),
    CARDS("Cards"),
    WALLET("Wallet"),
    NETBANKING("Net Banking"),
    BUYNOWPAYLATER("Buy Now Pay Later"),
    EMI("EMI"),
    // Express checkout: each tab holds that wallet's button
    GOOGLEPAY("Google Pay"),
    APPLEPAY("Apple Pay"),
    REVOLUTPAY("Revolut Pay"),
    AFFIRM("Affirm");

    val isExpressButton: Boolean
        get() = this == GOOGLEPAY || this == APPLEPAY || this == REVOLUTPAY || this == AFFIRM
}

/** A lone method stays and says why it cannot be used; among several, unusable ones are hidden. */
internal fun visibleTabs(
    requested: List<PaymentMethodTab>,
    offers: (PaymentMethodTab) -> Boolean,
    unavailable: Set<PaymentMethodTab>
): List<PaymentMethodTab> =
    if (requested.size == 1) requested
    else requested.filter { offers(it) && it !in unavailable }
