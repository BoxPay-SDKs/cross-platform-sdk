package com.crossplatform.sdk.presentation

import android.graphics.BitmapFactory
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

@OptIn(ExperimentalEncodingApi::class)
internal actual suspend fun decodeQrCode(base64: String): String? = withContext(Dispatchers.Default) {
    runCatching {
        val bytes = Base64.decode(base64.substringAfter("base64,", base64))
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.let { bitmap ->
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            decodeQrPixels(pixels, bitmap.width, bitmap.height)
        }
    }.getOrNull()
}

/** [argbPixels] is row by row, as returned by Bitmap.getPixels. */
internal fun decodeQrPixels(argbPixels: IntArray, width: Int, height: Int): String? {
    // ZXing ignores alpha, so a transparent background would read as black
    val opaquePixels = IntArray(argbPixels.size) { index ->
        val pixel = argbPixels[index]
        if ((pixel ushr 24) < 0x80) WHITE else pixel
    }
    val source = RGBLuminanceSource(width, height, opaquePixels)

    // The API sends a generated image, not a photo; the second try covers a QR with a logo or border
    return readQr(source, DecodeHintType.PURE_BARCODE) ?: readQr(source, DecodeHintType.TRY_HARDER)
}

private const val WHITE = 0xFFFFFFFF.toInt()

private fun readQr(source: LuminanceSource, mode: DecodeHintType): String? =
    runCatching {
        QRCodeReader().decode(
            BinaryBitmap(HybridBinarizer(source)),
            mapOf(mode to true, DecodeHintType.CHARACTER_SET to "UTF-8")
        ).text
    }.getOrNull()?.takeIf { it.isNotBlank() }
