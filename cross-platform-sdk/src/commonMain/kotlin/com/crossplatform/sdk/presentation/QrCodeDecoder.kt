package com.crossplatform.sdk.presentation

/**
 * Reads the text out of a base64 QR image. For PIX this text is the "copia e cola" code, which the
 * API only sends as an image. Returns null when the image holds no readable QR.
 */
internal expect suspend fun decodeQrCode(base64: String): String?
