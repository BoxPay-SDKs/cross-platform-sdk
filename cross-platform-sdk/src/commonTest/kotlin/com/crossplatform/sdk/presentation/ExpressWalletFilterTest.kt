package com.crossplatform.sdk.presentation

import com.crossplatform.sdk.domain.model.SelectedPaymentMethod
import kotlin.test.Test
import kotlin.test.assertEquals

class ExpressWalletFilterTest {

    private fun wallet(brand: String) = SelectedPaymentMethod(
        type = "Wallet",
        id = brand,
        displayName = brand,
        displayValue = brand,
        imageUrl = "",
        instrumentType = "",
        isLastUsed = false,
        isSelected = false,
        brand = brand
    )

    private val wallets = listOf("ApplePay", "GooglePay", "PayPal", "RevolutPay").map(::wallet)

    @Test
    fun `wallets shown as express buttons are removed`() {
        val result = wallets.withoutBrands(setOf("ApplePay", "googlepay", "RevolutPay"))

        assertEquals(listOf("PayPal"), result.map { it.brand })
    }

    @Test
    fun `wallets without an express button stay in the list`() {
        val result = wallets.withoutBrands(setOf("GooglePay"))

        assertEquals(listOf("ApplePay", "PayPal", "RevolutPay"), result.map { it.brand })
        assertEquals(wallets, wallets.withoutBrands(emptySet()))
    }

    @Test
    fun `Affirm shown as an express button is removed from the BNPL list`() {
        val bnpl = listOf("Affirm", "Klarna").map { wallet(it).copy(type = "BuyNowPayLater") }

        assertEquals(listOf("Klarna"), bnpl.withoutBrands(setOf("Affirm")).map { it.brand })
        assertEquals(bnpl, bnpl.withoutBrands(emptySet()))
    }
}
