package com.crossplatform.sdk.presentation

import com.crossplatform.sdk.domain.handler.ApplePayCapability
import com.crossplatform.sdk.domain.handler.ApplePayNetwork
import com.crossplatform.sdk.domain.handler.applePayCapabilitiesFor
import com.crossplatform.sdk.domain.handler.applePayNetworksFor
import com.crossplatform.sdk.domain.handler.firstNonBlank
import com.crossplatform.sdk.domain.model.SurchargeModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ApplePayRulesTest {

    @Test
    fun `session network names map to Apple Pay networks`() {
        assertEquals(
            listOf(
                ApplePayNetwork.VISA, ApplePayNetwork.MASTERCARD, ApplePayNetwork.AMEX,
                ApplePayNetwork.DISCOVER, ApplePayNetwork.JCB, ApplePayNetwork.MAESTRO
            ),
            applePayNetworksFor(listOf("Visa", "Master Card", "American Express", "discover", "JCB", "Maestro"))
        )
        assertEquals(listOf(ApplePayNetwork.AMEX), applePayNetworksFor(listOf("amex", "unknown")))
    }

    @Test
    fun `no recognised network falls back to Visa Mastercard and Amex`() {
        val fallback = listOf(ApplePayNetwork.VISA, ApplePayNetwork.MASTERCARD, ApplePayNetwork.AMEX)

        assertEquals(fallback, applePayNetworksFor(emptyList()))
        assertEquals(fallback, applePayNetworksFor(listOf("unknown")))
    }

    @Test
    fun `capabilities map by name and ignore the rest`() {
        assertEquals(
            listOf(ApplePayCapability.EMV, ApplePayCapability.CREDIT, ApplePayCapability.DEBIT),
            applePayCapabilitiesFor(listOf("supportsEMV", "supportsCredit", "supportsDebit", "supports3DS"))
        )
        assertEquals(emptyList(), applePayCapabilitiesFor(emptyList()))
    }

    @Test
    fun `merchant identifier is the first one configured`() {
        assertEquals("merchant.session", firstNonBlank("merchant.session", "merchant.app", "merchant.plist"))
        assertEquals("merchant.app", firstNonBlank(null, "merchant.app", "merchant.plist"))
        assertEquals("merchant.plist", firstNonBlank("", "  ", "merchant.plist"))
    }

    @Test
    fun `there is no built in merchant identifier`() {
        assertNull(firstNonBlank(null, "", null))
    }

    @Test
    fun `express surcharge is taken back off the total`() {
        fun surcharge(applicableOn: String, amount: Double) =
            SurchargeModel(applicableOn, "Fee", "code", "", "", amount, "")
        val surcharges = listOf(
            surcharge("applepay", 2.0), surcharge("wallet", 3.0),
            surcharge("card", 5.0), surcharge("", 1.0)
        )

        assertEquals(101.0, amountWithoutExpressSurcharge(106.0, surcharges, "applepay"))
    }

    @Test
    fun `total is only worked out again when nothing else owns it`() {
        assertTrue(canRecalculateAmount(isLoading = false, isSwipeSheetOpen = false, isPaid = false))
        assertFalse(canRecalculateAmount(isLoading = true, isSwipeSheetOpen = false, isPaid = false))
        assertFalse(canRecalculateAmount(isLoading = false, isSwipeSheetOpen = true, isPaid = false))
        assertFalse(canRecalculateAmount(isLoading = false, isSwipeSheetOpen = false, isPaid = true))
    }
}
