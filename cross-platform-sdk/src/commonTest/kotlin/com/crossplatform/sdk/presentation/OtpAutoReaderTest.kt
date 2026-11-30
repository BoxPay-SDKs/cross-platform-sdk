package com.crossplatform.sdk.presentation

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class OtpAutoReaderTest {

    @Test
    fun extracts_exact_length_code() =
        assertEquals("123456", extractOtpDigits("123456 is your OTP for payment", 6))

    @Test
    fun prefers_exact_length_over_other_numbers() =
        assertEquals("482913", extractOtpDigits("Ref 98765432. OTP 482913 for Rs 1500", 6))

    @Test
    fun falls_back_to_4_to_8_digit_run_when_no_exact_match() =
        assertEquals("1234", extractOtpDigits("Your code is 1234", 6))

    @Test
    fun returns_null_when_no_code() =
        assertNull(extractOtpDigits("Your payment was successful", 6))

    @Test
    fun ignores_digits_embedded_in_longer_numbers() =
        assertNull(extractOtpDigits("Card 4111111111111111 charged", 6))

    @Test
    fun handles_code_followed_by_punctuation() =
        assertEquals("654321", extractOtpDigits("Use OTP 654321.", 6))

    @Test
    fun four_digit_expected_length() =
        assertEquals("7788", extractOtpDigits("OTP: 7788 valid 5 mins", 4))

    @Test
    fun empty_message_returns_null() =
        assertNull(extractOtpDigits("", 6))
}
