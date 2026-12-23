package com.crossplatform.sdk.presentation

import com.crossplatform.sdk.domain.handler.ApplePayExpressCheckoutConfig
import com.crossplatform.sdk.domain.handler.GooglePayExpressCheckoutConfig
import com.crossplatform.sdk.domain.model.MainScreenModel
import com.crossplatform.sdk.domain.model.SurchargeModel

internal fun MainScreenModel.googlePayConfig() = GooglePayExpressCheckoutConfig(
    gateway = googlePayAdditionData?.gateway ?: "",
    merchantName = googlePayAdditionData?.merchantName ?: "",
    siteReference = googlePayAdditionData?.siteReference ?: "",
    merchantId = googlePayAdditionData?.merchantId ?: "",
    allowedPaymentMethods = googlePayAdditionData?.allowedPaymentMethods ?: emptyList()
)

/** A null [ApplePayExpressCheckoutConfig.merchantIdentifier] falls back to the host app's own. */
internal fun MainScreenModel.applePayConfig() = ApplePayExpressCheckoutConfig(
    gateway = applePayAdditionData?.gateway ?: "",
    merchantName = applePayAdditionData?.merchantName ?: "",
    siteReference = applePayAdditionData?.siteReference ?: "",
    merchantCapabilities = applePayAdditionData?.merchantCapabilities ?: emptyList(),
    supportedNetworks = applePayAdditionData?.supportedNetworks ?: emptyList(),
    merchantIdentifier = applePayAdditionData?.merchantIdentifier,
    countryCode = applePayAdditionData?.countryCode
)

/** Surcharge codes sent with an express payment, from the same filter as the amount shown. */
internal fun expressSurchargeCodes(
    surcharges: List<SurchargeModel>,
    method: String,
    isTablet: Boolean
): List<String>? = surchargesFor(surcharges, method, "", isTablet)
    .map { it.surchargeCode }
    .ifEmpty { null }
