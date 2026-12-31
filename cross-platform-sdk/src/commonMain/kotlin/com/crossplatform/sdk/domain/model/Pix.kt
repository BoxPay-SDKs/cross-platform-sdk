package com.crossplatform.sdk.domain.model

internal const val CPF_LENGTH = 11

/** True for the `instrumentTypeValue` of PIX, e.g. "pix/qr". */
internal fun isPixInstrument(instrumentType: String): Boolean =
    instrumentType.startsWith("pix", ignoreCase = true)

/** "12345678909" -> "123.456.789-09". Also formats a CPF that is still being typed. */
internal fun formatCpf(digits: String): String = buildString {
    digits.forEachIndexed { index, digit ->
        when (index) {
            3, 6 -> append('.')
            9 -> append('-')
        }
        append(digit)
    }
}
