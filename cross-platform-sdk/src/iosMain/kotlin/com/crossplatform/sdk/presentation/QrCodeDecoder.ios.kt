package com.crossplatform.sdk.presentation

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import platform.CoreImage.CIDetector
import platform.CoreImage.CIDetectorAccuracy
import platform.CoreImage.CIDetectorAccuracyHigh
import platform.CoreImage.CIDetectorTypeQRCode
import platform.CoreImage.CIImage
import platform.CoreImage.CIQRCodeFeature
import platform.Foundation.NSData
import platform.Foundation.create

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
internal actual suspend fun decodeQrCode(base64: String): String? = withContext(Dispatchers.Default) {
    runCatching {
        val data = NSData.create(
            base64EncodedString = base64.substringAfter("base64,", base64),
            options = 0u
        )
        val image = data?.let { CIImage.imageWithData(it) }
        val detector = CIDetector.detectorOfType(
            type = CIDetectorTypeQRCode,
            context = null,
            options = mapOf<Any?, Any?>(CIDetectorAccuracy to CIDetectorAccuracyHigh)
        )
        image?.let { detector?.featuresInImage(it) }
            ?.firstNotNullOfOrNull { (it as? CIQRCodeFeature)?.messageString }
            ?.takeIf { it.isNotBlank() }
    }.getOrNull()
}
