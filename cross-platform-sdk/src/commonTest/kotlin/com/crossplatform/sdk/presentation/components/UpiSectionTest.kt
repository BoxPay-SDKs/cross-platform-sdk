package com.crossplatform.sdk.presentation.components

import kotlin.test.Test
import kotlin.test.assertEquals

class UpiSectionTest {

    private fun section(
        current: UpiSection = UpiSection.NONE,
        isExpanded: Boolean = true,
        selectedId: String = "",
        isIntentEnabled: Boolean = true,
        canShowApps: Boolean = true
    ) = upiSectionFor(current, isExpanded, selectedId, isIntentEnabled, canShowApps)

    @Test
    fun `an open section with apps shows the apps row`() {
        assertEquals(UpiSection.INTENT, section())
    }

    @Test
    fun `closing resets the inner section`() {
        assertEquals(UpiSection.NONE, section(current = UpiSection.QR, isExpanded = false))
    }

    @Test
    fun `the shopper's own choice is kept`() {
        assertEquals(UpiSection.COLLECT, section(current = UpiSection.COLLECT))
    }

    @Test
    fun `apps row stays closed for a saved UPI, no intent, or no apps`() {
        assertEquals(UpiSection.NONE, section(selectedId = "saved_1"))
        assertEquals(UpiSection.NONE, section(isIntentEnabled = false))
        assertEquals(UpiSection.NONE, section(canShowApps = false))
    }
}
