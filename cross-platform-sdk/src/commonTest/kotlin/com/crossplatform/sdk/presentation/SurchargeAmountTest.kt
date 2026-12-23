package com.crossplatform.sdk.presentation

import com.crossplatform.sdk.domain.model.SurchargeModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SurchargeAmountTest {

    private fun surcharge(
        code: String,
        applicableOn: String,
        amount: Double,
        network: String = "",
        classification: String = ""
    ) = SurchargeModel(
        applicableOn = applicableOn,
        title = code,
        surchargeCode = code,
        network = network,
        classification = classification,
        amount = amount,
        description = ""
    )

    private fun codes(
        surcharges: List<SurchargeModel>,
        method: String,
        network: String = "",
        isTablet: Boolean = false
    ) = surchargesFor(surcharges, method, network, isTablet).map { it.surchargeCode }

    @Test
    fun `no applicable surcharge leaves the amount unchanged`() {
        val surcharges = listOf(surcharge("card", "card", 5.0))

        assertEquals(100.0, payableAmount(100.0, surcharges, "upi", "", false))
        assertNull(methodSurchargeFee(surcharges, "upi", "", false))
    }

    @Test
    fun `an entry without applicableOn applies to every method but is not a method fee`() {
        val surcharges = listOf(surcharge("platform", "", 2.0))

        assertEquals(102.0, payableAmount(100.0, surcharges, "", "", false))
        assertEquals(102.0, payableAmount(100.0, surcharges, "card", "VISA", false))
        assertNull(methodSurchargeFee(surcharges, "card", "VISA", false))
    }

    @Test
    fun `a surcharge for another network does not apply`() {
        val surcharges = listOf(surcharge("visa", "card", 5.0, network = "VISA"))

        assertEquals(100.0, payableAmount(100.0, surcharges, "card", "RuPay", false))
        assertEquals(105.0, payableAmount(100.0, surcharges, "card", "visa", false))
    }

    @Test
    fun `an entry without applicableOn still has to match its network`() {
        val surcharges = listOf(surcharge("collect", "", 2.0, network = "Collect"))

        assertEquals(emptyList(), codes(surcharges, "card", "VISA"))
        assertEquals(listOf("collect"), codes(surcharges, "upi", "Collect"))
    }

    @Test
    fun `a classified card entry is skipped for a saved card`() {
        val surcharges = listOf(
            surcharge("any_card", "card", 5.0),
            surcharge("credit", "card", 9.0, classification = "Credit")
        )

        assertEquals(listOf("any_card"), codes(surcharges, "card", "VISA"))
        assertEquals(5.0, methodSurchargeFee(surcharges, "card", "VISA", false))
    }

    @Test
    fun `a QR only entry applies on a tablet and not on a phone`() {
        val surcharges = listOf(surcharge("qr", "upi", 3.0, network = "UpiQr"))

        assertEquals(103.0, payableAmount(100.0, surcharges, "upi", "UpiQr", isTablet = true))
        assertEquals(100.0, payableAmount(100.0, surcharges, "upi", "UpiQr", isTablet = false))
    }

    @Test
    fun `google pay is also charged the wallet surcharge`() {
        val surcharges = listOf(surcharge("wallet", "wallet", 4.0))

        assertEquals(listOf("wallet"), codes(surcharges, "googlepay"))
    }

    @Test
    fun `closing every section removes the method surcharge`() {
        val surcharges = listOf(surcharge("platform", "", 2.0), surcharge("upi", "upi", 11.0))

        assertEquals(113.0, payableAmount(100.0, surcharges, "upi", "", false))
        assertEquals(102.0, payableAmount(100.0, surcharges, "", "", false))
    }

    // ── express checkout in components ────────────────────────────────────

    @Test
    fun `express codes cover global, wallet and own surcharges only`() {
        val surcharges = listOf(
            surcharge("all", "", 8.0),
            surcharge("wallet", "wallet", 3.0),
            surcharge("gpay", "googlepay", 2.0),
            surcharge("card", "card", 5.0)
        )

        assertEquals(listOf("all", "wallet", "gpay"), expressSurchargeCodes(surcharges, "googlepay", false))
        assertEquals(listOf("all", "wallet"), expressSurchargeCodes(surcharges, "applepay", false))
        assertNull(expressSurchargeCodes(listOf(surcharge("card", "card", 5.0)), "googlepay", false))
    }

    @Test
    fun `wallet amount applies the discount before adding the wallet surcharge`() {
        val surcharges = listOf(surcharge("wallet", "wallet", 3.0))

        assertEquals(453.0, payableAmount(500.0 - 50.0, surcharges, "applepay", "", false))
    }

    @Test
    fun `decimal amounts stay correct to the cent`() {
        val surcharges = listOf(surcharge("all", "", 0.2))

        assertEquals(100.3, payableAmount(100.1, surcharges, "googlepay", "", false), 0.001)
    }
}
