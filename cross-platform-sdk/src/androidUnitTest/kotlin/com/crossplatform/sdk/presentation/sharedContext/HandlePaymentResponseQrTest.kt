package com.crossplatform.sdk.presentation.sharedContext

import com.crossplatform.sdk.data.ApiResponse
import com.crossplatform.sdk.data.handler.CheckoutDetailsHandler
import com.crossplatform.sdk.data.model.PaymentMethodPostResponse
import com.crossplatform.sdk.data.sdkErrorJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HandlePaymentResponseQrTest {

    // CheckoutDetailsHandler needs a main dispatcher as soon as it is loaded
    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        CheckoutDetailsHandler.resetToDefault()
    }

    @After
    fun tearDown() {
        CheckoutDetailsHandler.resetToDefault()
        Dispatchers.resetMain()
    }

    private suspend fun eventsFor(qrTextField: String): List<String> {
        val response = sdkErrorJson.decodeFromString<PaymentMethodPostResponse>(
            """
            {"transactionId":"T1","transactionTimestampLocale":"x",
             "status":{"status":"RequiresAction","reason":"r","reasonCode":"c"},
             "actions":[{"type":"qrCode","content":"IMG","expirySec":600$qrTextField}],
             "paymentMethod":{"type":"PIX","brand":"PixQr"}}
            """
        )
        val events = mutableListOf<String>()
        handlePaymentResponse(
            response = ApiResponse.Success(response, 200),
            onOpenQr = { content, expiry -> events += "qr:$content:$expiry" },
            onQrText = { events += "text:$it" },
            errorMessage = "",
            setIsBoxPayAnimationVisible = {}
        )
        return events
    }

    @Test
    fun handsOverTheCodeBeforeTheQr() = runTest {
        assertEquals(listOf("text:PIX-CODE", "qr:IMG:600"), eventsFor(",\"qrText\":\"PIX-CODE\""))
    }

    @Test
    fun opensTheQrAloneWhenThereIsNoCode() = runTest {
        assertEquals(listOf("qr:IMG:600"), eventsFor(""))
        assertEquals(listOf("qr:IMG:600"), eventsFor(",\"qrText\":\"\""))
    }
}
