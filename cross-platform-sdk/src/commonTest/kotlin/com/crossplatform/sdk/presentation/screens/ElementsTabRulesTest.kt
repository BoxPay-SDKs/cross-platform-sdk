package com.crossplatform.sdk.presentation.screens

import com.crossplatform.sdk.domain.model.MainScreenModel
import com.crossplatform.sdk.domain.model.PaymentMethodTab
import com.crossplatform.sdk.domain.model.TransactionStatusEnum
import com.crossplatform.sdk.domain.model.visibleTabs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ElementsTabRulesTest {

    private fun session(flags: MainScreenModel.MethodFlags) = MainScreenModel(
        status = TransactionStatusEnum.NOACTION,
        transactionId = "", orderId = "", totalAmount = 100.0,
        successfulTimeStamp = "", successfulPaymentMethod = "",
        currencySymbol = "", countryCode = "GB", currencyCode = "GBP",
        methodFlags = flags, orderDetails = null, sessionExpiryTimer = "",
        revolutPublicKey = null, affirmPublicKey = null,
        googlePayAdditionData = null, applePayAdditionData = null,
        walletPaymentMethod = emptyList(), netBankingPaymentMethod = emptyList(),
        bnplPaymentMethod = emptyList(), paymentsAttemptExhausted = false
    )

    @Test
    fun `only the express tabs are express buttons`() {
        assertEquals(
            listOf(PaymentMethodTab.GOOGLEPAY, PaymentMethodTab.APPLEPAY, PaymentMethodTab.REVOLUTPAY, PaymentMethodTab.AFFIRM),
            PaymentMethodTab.entries.filter { it.isExpressButton }
        )
    }

    @Test
    fun `a session offers only what its flags enable`() {
        val session = session(MainScreenModel.MethodFlags(isGooglePayVisible = true, isCardsVisible = true))

        assertTrue(session.offers(PaymentMethodTab.GOOGLEPAY))
        assertTrue(session.offers(PaymentMethodTab.CARDS))
        assertFalse(session.offers(PaymentMethodTab.APPLEPAY))
        assertFalse(session.offers(PaymentMethodTab.WALLET))
    }

    @Test
    fun `unusable tabs are hidden among several but kept when alone`() {
        val requested = listOf(PaymentMethodTab.CARDS, PaymentMethodTab.APPLEPAY, PaymentMethodTab.GOOGLEPAY)
        val offered = { tab: PaymentMethodTab -> tab != PaymentMethodTab.APPLEPAY }

        assertEquals(listOf(PaymentMethodTab.CARDS), visibleTabs(requested, offered, setOf(PaymentMethodTab.GOOGLEPAY)))
        assertEquals(
            listOf(PaymentMethodTab.APPLEPAY),
            visibleTabs(listOf(PaymentMethodTab.APPLEPAY), offered, setOf(PaymentMethodTab.APPLEPAY))
        )
    }
}
