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
    fun falls_back_to_run_within_min_and_expected_length() =
        assertEquals("1234", extractOtpDigits("Your code is 1234", 6, minLength = 4))

    @Test
    fun does_not_mistake_amount_for_otp_when_below_min_length() =
        assertNull(extractOtpDigits("Rs 1500 debited. OTP 12345", 6, minLength = 6))

    @Test
    fun amount_is_not_returned_when_otp_has_no_exact_match_and_min_is_5() =
        assertEquals("12345", extractOtpDigits("Rs 1500 debited. OTP 12345", 6, minLength = 5))

    @Test
    fun no_fallback_by_default() =
        assertNull(extractOtpDigits("Your code is 1234", 6))

    @Test
    fun ignores_runs_longer_than_expected() =
        assertNull(extractOtpDigits("Ref 98765432 only", 6, minLength = 4))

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

    @Test
    fun longer_otp_wins_over_shorter_amount_within_range() =
        assertEquals("12345", extractOtpDigits("Rs 1500 debited. OTP 12345", 6, minLength = 4))

    @Test
    fun zero_min_length_never_returns_empty_code() =
        assertNull(extractOtpDigits("no digits here", 6, minLength = 0))

    @Test
    fun non_positive_expected_length_returns_null() =
        assertNull(extractOtpDigits("123456", 0))

    @Test
    fun min_length_above_expected_is_treated_as_exact_only() =
        assertEquals("123456", extractOtpDigits("OTP 123456", 6, minLength = 8))
}
