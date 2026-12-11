package com.crossplatform.sdk.domain.handler

import com.crossplatform.sdk.data.handler.CheckoutDetailsHandler
import kotlin.math.roundToLong

// Apple Pay decisions that need no PassKit types, kept here so they can be unit tested.

internal enum class ApplePayNetwork { VISA, MASTERCARD, AMEX, DISCOVER, JCB, MAESTRO }

/** Capabilities on top of 3DS, which is always required. */
internal enum class ApplePayCapability { EMV, CREDIT, DEBIT }

internal fun applePayNetworksFor(names: List<String>): List<ApplePayNetwork> =
    names.mapNotNull {
        when (it.lowercase().replace(" ", "")) {
            "visa" -> ApplePayNetwork.VISA
            "mastercard" -> ApplePayNetwork.MASTERCARD
            "amex", "americanexpress" -> ApplePayNetwork.AMEX
            "discover" -> ApplePayNetwork.DISCOVER
            "jcb" -> ApplePayNetwork.JCB
            "maestro" -> ApplePayNetwork.MAESTRO
            else -> null
        }
    }.ifEmpty {
        listOf(ApplePayNetwork.VISA, ApplePayNetwork.MASTERCARD, ApplePayNetwork.AMEX)
    }

internal fun applePayCapabilitiesFor(names: List<String>): List<ApplePayCapability> =
    names.mapNotNull {
        when (it.lowercase()) {
            "supportsemv" -> ApplePayCapability.EMV
            "supportscredit" -> ApplePayCapability.CREDIT
            "supportsdebit" -> ApplePayCapability.DEBIT
            else -> null
        }
    }

/** The first value that is set, in priority order. Null when none is. */
internal fun firstNonBlank(vararg values: String?): String? =
    values.firstOrNull { !it.isNullOrBlank() }?.trim()

/** Amount as given to PassKit: up to 3 decimals, which drops floating point noise. */
internal fun applePayAmountText(amount: Double): String =
    ((amount * 1000).roundToLong() / 1000.0).toString()

/** The outcome of an authorised payment. The token is empty on the Simulator. */
internal fun applePayTokenResult(token: String): ExpressCheckoutPaymentResult =
    if (token.isNotBlank()) ExpressCheckoutPaymentResult.Success(applePayToken = token)
    else ExpressCheckoutPaymentResult.Failure("Apple Pay returned an empty payment token")

/** What the checkout does once the Apple Pay sheet is done with. */
internal fun handleApplePayResult(
    result: ExpressCheckoutPaymentResult,
    amountToRestore: Double,
    onPay: (token: String) -> Unit,
    onStopLoader: () -> Unit,
    onUnavailable: () -> Unit,
    onFailed: () -> Unit
) {
    if (result is ExpressCheckoutPaymentResult.Success) {
        onPay(result.applePayToken ?: "")
        return
    }
    CheckoutDetailsHandler.setAmount(amountToRestore)
    onStopLoader()
    if (result is ExpressCheckoutPaymentResult.Failure) {
        if (result.canUseAnotherMethod) onUnavailable() else onFailed()
    }
}
