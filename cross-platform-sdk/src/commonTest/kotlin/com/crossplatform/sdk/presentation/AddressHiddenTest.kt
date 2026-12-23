package com.crossplatform.sdk.presentation

import com.crossplatform.sdk.data.handler.CheckoutDetailsHandler
import com.crossplatform.sdk.data.handler.UserDataHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

@OptIn(ExperimentalCoroutinesApi::class)
class AddressHiddenTest {

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        CheckoutDetailsHandler.resetToDefault()   // the Address setting is off by default
        UserDataHandler.set(
            firstName = "Jane", lastName = "Doe", email = "jane@example.com", dob = null, pan = null,
            address1 = "1 Example Street", address2 = null, city = "London", state = "London",
            pincode = "AB1 2CD", labelType = null, labelName = null, uniqueId = ""
        )
    }

    @AfterTest
    fun tearDown() {
        UserDataHandler.resetToDefault()
        Dispatchers.resetMain()
    }

    @Test
    fun `a saved address is not shown when the Address setting is off`() {
        assertEquals("", buildAddressString())
        assertFalse(buildAddressAndUserDetailsString().contains("1 Example Street"))
    }
}
