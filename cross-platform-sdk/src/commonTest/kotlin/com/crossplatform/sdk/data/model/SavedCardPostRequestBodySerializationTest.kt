package com.crossplatform.sdk.data.model

import com.crossplatform.sdk.data.model.requestBody.SavedCardPostRequestBody
import com.crossplatform.sdk.data.model.requestBody.ShopperRequest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Locks the wire name of the swipe-to-pay flag: the backend's
 * `PaymentRequest` / `PaymentSessionExecutionRequest` read `swipeToPay`.
 */
class SavedCardPostRequestBodySerializationTest {

    private val json = Json

    private fun body(swipeToPay: Boolean?) = SavedCardPostRequestBody(
        browserData = BrowserData(
            screenHeight = "1", screenWidth = "1", acceptHeader = "*/*", userAgentHeader = "ua",
            browserLanguage = "en", ipAddress = "0.0.0.0", colorDepth = 24, javaEnabled = false,
            timeZoneOffSet = 0, packageId = "pkg",
        ),
        instrumentDetails = SavedCardPostRequestBody.Instrument(
            type = "card/token",
            card = SavedCardPostRequestBody.SavedCard(instrumentRef = "ref_1"),
        ),
        shopper = ShopperRequest(uniqueReference = "shopper_1", customFields = emptyList()),
        deviceDetails = DeviceDetails(
            browser = "b", platformVersion = "1", deviceType = "mobile", deviceName = "d", deviceBrandName = "x",
        ),
        swipeToPay = swipeToPay,
    )

    @Test
    fun `swipeToPay true is serialized under the swipeToPay key`() {
        val obj = json.parseToJsonElement(json.encodeToString(body(swipeToPay = true))).jsonObject

        assertTrue(obj.getValue("swipeToPay").jsonPrimitive.boolean)
    }

    @Test
    fun `swipeToPay false is serialized as false`() {
        val obj = json.parseToJsonElement(json.encodeToString(body(swipeToPay = false))).jsonObject

        assertFalse(obj.getValue("swipeToPay").jsonPrimitive.boolean)
    }

    @Test
    fun `swipeToPay is omitted when unset so the backend sees null`() {
        val obj = json.parseToJsonElement(json.encodeToString(body(swipeToPay = null))).jsonObject

        assertEquals(false, obj.containsKey("swipeToPay"))
    }
}
