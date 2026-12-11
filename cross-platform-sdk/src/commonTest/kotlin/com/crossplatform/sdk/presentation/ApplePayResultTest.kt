package com.crossplatform.sdk.presentation

import com.crossplatform.sdk.data.handler.CheckoutDetailsHandler
import com.crossplatform.sdk.domain.handler.ExpressCheckoutPaymentResult
import com.crossplatform.sdk.domain.handler.handleApplePayResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class ApplePayResultTest {

    private val events = mutableListOf<String>()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        CheckoutDetailsHandler.setAmount(110.0)
    }

    @AfterTest
    fun tearDown() {
        CheckoutDetailsHandler.setAmount(0.0)
        Dispatchers.resetMain()
    }

    private fun handle(result: ExpressCheckoutPaymentResult) = handleApplePayResult(
        result = result,
        amountToRestore = 100.0,
        onPay = { events += "pay:$it" },
        onStopLoader = { events += "stopLoader" },
        onUnavailable = { events += "unavailable" },
        onFailed = { events += "failed" }
    )

    @Test
    fun `success pays with the token and keeps the charged amount`() {
        handle(ExpressCheckoutPaymentResult.Success(applePayToken = "token"))

        assertEquals(listOf("pay:token"), events)
        assertEquals(110.0, CheckoutDetailsHandler.checkoutDetails.amount)
    }

    @Test
    fun `cancel restores the amount and stops the loader`() {
        handle(ExpressCheckoutPaymentResult.Cancelled)

        assertEquals(listOf("stopLoader"), events)
        assertEquals(100.0, CheckoutDetailsHandler.checkoutDetails.amount)
    }

    @Test
    fun `failure restores the amount and fails the payment`() {
        handle(ExpressCheckoutPaymentResult.Failure("declined"))

        assertEquals(listOf("stopLoader", "failed"), events)
        assertEquals(100.0, CheckoutDetailsHandler.checkoutDetails.amount)
    }

    @Test
    fun `a sheet that cannot open does not fail the session`() {
        handle(ExpressCheckoutPaymentResult.Failure("not configured", canUseAnotherMethod = true))

        assertEquals(listOf("stopLoader", "unavailable"), events)
        assertEquals(100.0, CheckoutDetailsHandler.checkoutDetails.amount)
    }
}
