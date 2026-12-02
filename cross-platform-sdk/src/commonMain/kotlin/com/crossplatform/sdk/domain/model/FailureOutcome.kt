package com.crossplatform.sdk.domain.model


internal sealed interface FailureOutcome {
    /** Retries are left: show the actual error message. */
    data object ShowError : FailureOutcome
    /** Checkout-level limit reached. */
    data object CheckoutLimitReached : FailureOutcome
    /** A payment method hit its limit; [availableMethods] are the ones still usable. */
    data class PaymentLimitReached(val availableMethods: List<String>) :
        FailureOutcome

    data object CardLimitReached : FailureOutcome
}