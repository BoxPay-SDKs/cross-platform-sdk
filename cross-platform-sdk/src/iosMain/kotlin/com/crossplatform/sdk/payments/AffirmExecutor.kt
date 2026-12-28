package com.crossplatform.sdk.payments

import com.crossplatform.sdk.domain.handler.AffirmExpressCheckoutConfig

/**
 * Opens Affirm on iOS. This SDK does not include Affirm's, so an app that wants Affirm adds the
 * AffirmSDK pod itself and registers an executor before showing the checkout:
 *
 *     AffirmBridgeRegistry.shared.executor = BoxPayAffirmExecutor()
 *
 * BoxPayAffirmExecutor is ready to copy from affirm/ios/BoxPayAffirmExecutor.swift.
 * With no executor registered, Affirm is not offered.
 */
interface AffirmExecutor {
    /** Call exactly one of the [callback] functions, once, on the main thread. */
    fun launch(checkout: AffirmExecutorCheckout, callback: AffirmExecutorCallback)
}

interface AffirmExecutorCallback {
    fun onSuccess(checkoutToken: String)
    fun onCancelled()
    fun onFailure(message: String)
}

object AffirmBridgeRegistry {
    var executor: AffirmExecutor? = null
}

/** Amounts are in major units (dollars, not cents). */
class AffirmExecutorCheckout internal constructor(
    val publicKey: String,
    val merchantName: String,
    val isSandbox: Boolean,
    val orderId: String?,
    val items: List<AffirmExecutorItem>,
    val shippingAmount: Double,
    val taxAmount: Double,
    val totalAmount: Double,
    val address: AffirmExecutorAddress
)

class AffirmExecutorItem internal constructor(
    val name: String,
    val sku: String,
    val unitPrice: Double,
    val quantity: Int,
    val url: String
)

class AffirmExecutorAddress internal constructor(
    val fullName: String,
    val street1: String,
    val street2: String?,
    val city: String,
    val regionCode: String,
    val postalCode: String,
    val country: String
)

private const val FALLBACK_URL = "https://www.boxpay.tech"

internal fun AffirmExpressCheckoutConfig.toExecutorCheckout(totalAmount: Double, isSandbox: Boolean) =
    AffirmExecutorCheckout(
        publicKey = publicKey,
        merchantName = merchantName,
        isSandbox = isSandbox,
        orderId = orderId.ifBlank { null },
        items = items.mapIndexed { index, item ->
            AffirmExecutorItem(
                name = item.name,
                // Index suffix keeps same-named items apart
                sku = "${item.sku.ifBlank { "item" }}-$index",
                unitPrice = item.unitPrice,
                quantity = item.quantity,
                url = item.url?.takeIf { it.isNotBlank() } ?: FALLBACK_URL
            )
        },
        shippingAmount = shippingAmount,
        taxAmount = taxAmount,
        totalAmount = totalAmount,
        address = AffirmExecutorAddress(
            fullName = shippingAddress.fullName,
            street1 = shippingAddress.street1,
            street2 = shippingAddress.street2,
            city = shippingAddress.city,
            regionCode = shippingAddress.regionCode,
            postalCode = shippingAddress.postalCode,
            country = shippingAddress.country
        )
    )
