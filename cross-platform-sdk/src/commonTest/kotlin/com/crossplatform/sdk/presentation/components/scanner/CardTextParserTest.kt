package com.crossplatform.sdk.presentation.components.scanner

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TestTimeSource

class CardTextParserTest {

    private fun expiry(line: String): String? {
        val card = CardTextParser.parse(listOf(line))
        return card.expiryMonth?.let { "$it/${card.expiryYear}" }
    }

    @Test
    fun readsExpiryFromNoisyLines() {
        assertEquals("12/28", expiry("THRU12/28"))
        assertEquals("08/28", expiry("O8/28"))
        assertEquals("12/28", expiry("12/2028"))
        assertEquals("12/28", expiry("VALID FROM 01/23VALID THRU12/28"))
        assertEquals("12/28", expiry("4111 1111 1111 1111 12/28"))
        assertEquals("11/29", expiry("YASR 11/22911/29"))
        assertEquals("11/29", expiry("11/22 Y1 1/ 29"))
    }

    @Test
    fun ignoresTrailingDigitsAndStartDates() {
        assertEquals("12/27", expiry("12/27 10/999"))
        assertNull(expiry("MEMBER SINCE 05/19"))
        assertNull(expiry("VALID FROM 01/23"))
    }

    @Test
    fun readsStackedNumberWithMisreadCharacter() {
        val card = CardTextParser.parse(listOf("4111", "11I1", "1111", "1111"))
        assertEquals("4111111111111111", card.cardNumber)
    }

    @Test
    fun waitsForALateExpiry() {
        val clock = TestTimeSource()
        val aggregator = CardScanAggregator(timeSource = clock)
        val number = ScannedCard(cardNumber = "4111111111111111")
        repeat(10) {
            assertNull(aggregator.accept(number))
            clock += 100.milliseconds
        }
        val result = aggregator.accept(number.copy(expiryMonth = "12", expiryYear = "28"))
        assertEquals("12", result?.expiryMonth)
    }

    @Test
    fun finishesWithoutExpiryAfterTheWait() {
        val clock = TestTimeSource()
        val aggregator = CardScanAggregator(timeSource = clock)
        val number = ScannedCard(cardNumber = "4111111111111111")
        repeat(3) { assertNull(aggregator.accept(number)) }
        clock += 2500.milliseconds
        val result = aggregator.accept(ScannedCard())
        assertEquals("4111111111111111", result?.cardNumber)
        assertNull(result?.expiryMonth)
    }
}
