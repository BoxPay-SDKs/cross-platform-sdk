package com.crossplatform.sdk.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class PaymentMethodPostResponse(
    @SerialName("transactionId") val transactionId: String,
    @SerialName("transactionTimestampLocale") val transactionTimestampLocale: String,
    @SerialName("status") val status: TransactionStatus,
    @SerialName("actions") val actions: List<PaymentActions>? = null,
    @SerialName("paymentMethod") val paymentMethod: Method,
    @SerialName("additionalData") val additionalData : Additional? = null
)

@Serializable
data class Additional(
    @SerialName("last4Digits") val last4Digits : String? = null
)

@Serializable
internal data class TransactionStatus(
    @SerialName("status") val status: String,
    @SerialName("reason") val reason: String,
    @SerialName("reasonCode") val reasonCode: String
)

@Serializable
internal data class PaymentActions(
    @SerialName("method") val method: String? = null,
    @SerialName("url") val url: String? = null,
    @SerialName("type") val type: String? = null,
    @SerialName("htmlPageString") val htmlPageString: String? = null,
    @SerialName("content") val content: String? = null,
    @SerialName("qrText") val qrText: String? = null,
    @SerialName("token") val token : String? = null,
    @SerialName("expirySec") val expirySec : Int? = null,
    @SerialName("minLength") val minLength : Int? = null,
    @SerialName("maxLength") val maxLength: Int? = null,
    @SerialName("data") val data: Map<String, String>? = null,
    @SerialName("encryptionKey") val encryptionKey : String? = null,
    @SerialName("algo") val algo : String? = null,
    @SerialName("keyId") val keyId : String? = null,
    @SerialName("certificateFingerprint") val certificateFingerprint : String? = null,
    @SerialName("outputField") val outputField : String? = null,
)

@Serializable
internal data class Method(
    @SerialName("type") val type: String?,
    @SerialName("brand") val brand : String?,
    @SerialName("issuerTitle") val issuerTitle : String? = null
)