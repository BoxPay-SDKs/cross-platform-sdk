package com.crossplatform.sdk.payments

import android.app.Activity
import androidx.activity.ComponentActivity
import com.affirm.android.Affirm
import com.affirm.android.model.CardDetails
import com.affirm.android.model.Checkout
import com.affirm.android.model.VcnReason
import com.crossplatform.BoxPayElementsView
import com.crossplatform.sdk.domain.handler.AffirmAddress
import com.crossplatform.sdk.domain.handler.AffirmCheckoutItem
import com.crossplatform.sdk.domain.handler.AffirmExpressCheckoutConfig
import com.crossplatform.sdk.domain.handler.ExpressCheckoutPaymentRequest
import com.crossplatform.sdk.domain.handler.ExpressCheckoutPaymentResult
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.mockkStatic
import io.mockk.runs
import io.mockk.unmockkObject
import io.mockk.unmockkStatic
import io.mockk.verify
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AffirmSDKTest {

    private lateinit var activity: ComponentActivity
    private val checkouts = mutableListOf<Checkout>()
    private val vcnFlags = mutableListOf<Boolean>()
    private val results = mutableListOf<ExpressCheckoutPaymentResult>()

    @Before
    fun setUp() {
        activity = Robolectric.buildActivity(ComponentActivity::class.java).create().get()
        mockkStatic(Affirm::class)
        every { Affirm.initialize(any()) } just runs
        every { Affirm.startCheckout(any<Activity>(), any<Checkout>(), any<Boolean>()) } answers {
            checkouts += secondArg<Checkout>()
            vcnFlags += thirdArg<Boolean>()
        }
        every { Affirm.handleCheckoutData(any(), any(), any(), any()) } returns false
        AffirmSDK.register(activity)
        AffirmSDK.configure(publicKey = "pk_test", merchantName = "Test Merchant", isSandbox = true)
    }

    @After
    fun tearDown() {
        unmockkStatic(Affirm::class)
    }

    @Test
    fun `items with the same or a blank sku keep separate keys`() {
        pay(items = listOf(item("Shirt"), item("Shirt"), item("")))

        val items = checkouts.single().items()!!
        assertEquals(setOf("Shirt-0", "Shirt-1", "item-2"), items.keys)
        items.forEach { (key, value) -> assertEquals(key, value.sku()) }
    }

    @Test
    fun `checkout is started with VCN on`() {
        pay()

        assertEquals(listOf(true), vcnFlags)
    }

    @Test
    fun `VCN success returns only the checkout token`() {
        // A strict mock: reading the card number, CVV or expiry would fail the test
        val card = mockk<CardDetails> { every { checkoutToken() } returns "tok_vcn" }
        pay()

        deliverVcn { onAffirmVcnCheckoutSuccess(card) }

        assertEquals(
            listOf<ExpressCheckoutPaymentResult>(
                ExpressCheckoutPaymentResult.Success(checkoutToken = "tok_vcn")
            ),
            results
        )
    }

    @Test
    fun `VCN cancel is reported as cancelled`() {
        pay()

        deliverVcn { onAffirmVcnCheckoutCancelled() }

        assertEquals(listOf<ExpressCheckoutPaymentResult>(ExpressCheckoutPaymentResult.Cancelled), results)
    }

    @Test
    fun `VCN cancel with a reason is reported as cancelled`() {
        pay()

        deliverVcn { onAffirmVcnCheckoutCancelledReason(mockk<VcnReason>()) }

        assertEquals(listOf<ExpressCheckoutPaymentResult>(ExpressCheckoutPaymentResult.Cancelled), results)
    }

    @Test
    fun `VCN error is reported as a failure with its message`() {
        pay()

        deliverVcn { onAffirmVcnCheckoutError("declined") }

        assertEquals("declined", (results.single() as ExpressCheckoutPaymentResult.Failure).message)
    }

    @Test
    fun `a repeated callback is delivered only once`() {
        pay()

        deliverVcn { onAffirmVcnCheckoutCancelled() }
        deliverVcn { onAffirmVcnCheckoutCancelled() }

        assertEquals(1, results.size)
    }

    @Test
    fun `an empty cart fails without opening Affirm`() {
        pay(items = emptyList())

        assertTrue(results.single() is ExpressCheckoutPaymentResult.Failure)
        assertTrue(checkouts.isEmpty())
    }

    @Test
    fun `an activity result skips Affirm when its SDK is not in the app`() {
        mockkObject(AffirmSupport)
        try {
            every { AffirmSupport.isAvailable() } returns false

            assertFalse(BoxPayElementsView.handleActivityResult(activity, 8002, Activity.RESULT_OK, null))
            verify(exactly = 0) { Affirm.handleCheckoutData(any(), any(), any(), any()) }
        } finally {
            unmockkObject(AffirmSupport)
        }
    }

    private fun deliverVcn(event: Affirm.VcnCheckoutCallbacks.() -> Unit) {
        every { Affirm.handleVcnCheckoutData(any(), any(), any(), any()) } answers {
            firstArg<Affirm.VcnCheckoutCallbacks>().event()
            true
        }
        AffirmSDK.handleActivityResult(activity, 8002, Activity.RESULT_OK, null)
    }

    private fun item(sku: String) =
        AffirmCheckoutItem(name = "Item", sku = sku, unitPrice = 10.0, quantity = 1)

    private fun pay(items: List<AffirmCheckoutItem> = listOf(item("sku"))) = AffirmSDK.pay(
        activity = activity,
        request = ExpressCheckoutPaymentRequest(amount = 30.0, currencyCode = "USD", countryCode = "US"),
        config = AffirmExpressCheckoutConfig(
            publicKey = "pk_test",
            orderId = "order_1",
            merchantName = "Test Merchant",
            items = items,
            shippingAddress = AffirmAddress(
                fullName = "Jane Doe",
                street1 = "1 Main St",
                city = "San Francisco",
                regionCode = "CA",
                postalCode = "94105"
            )
        )
    ) { results += it }
}
