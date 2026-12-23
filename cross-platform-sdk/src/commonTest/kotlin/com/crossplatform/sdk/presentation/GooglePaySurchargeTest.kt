package com.crossplatform.sdk.presentation

import com.crossplatform.sdk.domain.model.SurchargeModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GooglePaySurchargeTest {

    private fun surcharge(
        applicableOn: String,
        amount: Double = 5.0,
        network: String = "",
        title: String = "Fee"
    ) = SurchargeModel(
        applicableOn = applicableOn,
        title = title,
        surchargeCode = "code",
        network = network,
        classification = "",
        amount = amount,
        description = ""
    )

    @Test
    fun `googlepay maps to googlepay and wallet`() {
        assertEquals(setOf("googlepay", "wallet"), surchargeApplicableOn(" GooglePay "))
        assertEquals(setOf("applepay", "wallet"), surchargeApplicableOn("ApplePay"))
    }

    @Test
    fun `other methods map only to themselves`() {
        assertEquals(setOf("card"), surchargeApplicableOn("Card"))
        assertEquals(setOf("wallet"), surchargeApplicableOn("wallet"))
    }

    @Test
    fun `isPresentInSurchargeModel matches wallet surcharge for googlepay`() {
        assertTrue(isPresentInSurchargeModel(listOf(surcharge("WALLET")), "googlepay"))
    }

    @Test
    fun `isPresentInSurchargeModel does not match googlepay surcharge for wallet`() {
        assertFalse(isPresentInSurchargeModel(listOf(surcharge("googlepay")), "wallet"))
    }

    @Test
    fun `isPresentInSurchargeModel is false for unrelated method or empty list`() {
        assertFalse(isPresentInSurchargeModel(listOf(surcharge("card")), "googlepay"))
        assertFalse(isPresentInSurchargeModel(emptyList(), "googlepay"))
    }

    @Test
    fun `line items are empty when no surcharge applies`() {
        assertTrue(buildGooglePayLineItems(listOf(surcharge("card")), 100.0, "Subtotal").isEmpty())
    }

    @Test
    fun `line items contain subtotal then each surcharge`() {
        val items = buildGooglePayLineItems(
            listOf(
                surcharge("googlepay", 3.0, title = "Fee A"),
                surcharge("wallet", 2.0, title = "Fee B")
            ),
            totalAmount = 105.0,
            subTotalLabel = "Subtotal"
        )
        assertEquals(3, items.size)
        assertEquals("Subtotal", items[0].label)
        assertEquals(100.0, items[0].amount)
        assertTrue(items[0].isSubtotal)
        assertEquals(listOf("Fee A", "Fee B"), items.drop(1).map { it.label })
        assertTrue(items.drop(1).none { it.isSubtotal })
    }

    @Test
    fun `surcharge for every method is its own line and not part of the subtotal`() {
        val items = buildGooglePayLineItems(
            listOf(surcharge("", 5.0, title = "Platform fee")),
            totalAmount = 105.0,
            subTotalLabel = "Subtotal"
        )
        assertEquals(listOf(100.0, 5.0), items.map { it.amount })
        assertEquals("Platform fee", items[1].label)
    }

    @Test
    fun `network specific surcharges are excluded from line items`() {
        val items = buildGooglePayLineItems(
            listOf(surcharge("googlepay", 3.0, network = "visa")),
            103.0,
            "Subtotal"
        )
        assertTrue(items.isEmpty())
    }

    // The GBP 8 case: a surcharge with applicableOn = "" is already in the checkout total
    @Test
    fun `global surcharge is counted once when the total already includes it`() {
        val surcharges = listOf(surcharge("", 8.0, title = "Surcharge"))
        val total = payableAmount(100.0, surcharges, "", "", false)

        val items = buildGooglePayLineItems(surcharges, total, subTotalLabel = "Subtotal")

        assertEquals(108.0, total)
        assertEquals(listOf(100.0, 8.0), items.map { it.amount })
        assertEquals(total, items.sumOf { it.amount })
    }

    @Test
    fun `confirmation sheet total is subtotal plus each surcharge once`() {
        val surcharges = listOf(surcharge("", 8.0), surcharge("googlepay", 2.0))
        val subtotal = 100.0   // the sheet is given the amount without any surcharge

        val total = subtotal + expressSurcharges(surcharges, "googlepay").sumOf { it.amount }
        val items = buildGooglePayLineItems(surcharges, total, subTotalLabel = "Subtotal")

        assertEquals(110.0, total)
        assertEquals(listOf(100.0, 8.0, 2.0), items.map { it.amount })
    }
}
