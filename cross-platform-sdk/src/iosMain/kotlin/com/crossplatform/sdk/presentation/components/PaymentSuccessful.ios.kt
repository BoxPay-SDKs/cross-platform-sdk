package com.crossplatform.sdk.presentation.components

import com.crossplatform.sdk.domain.model.ReceiptData
import crossplatformsdk.cross_platform_sdk.generated.resources.Res
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import org.jetbrains.compose.resources.ExperimentalResourceApi
import platform.CoreGraphics.CGPointMake
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSMutableData
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.writeToURL
import platform.UIKit.NSFontAttributeName
import platform.UIKit.NSForegroundColorAttributeName
import platform.UIKit.UIBezierPath
import platform.UIKit.UIApplication
import platform.UIKit.UIColor
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UIFont
import platform.UIKit.UIGraphicsBeginPDFContextToData
import platform.UIKit.UIGraphicsBeginPDFPage
import platform.UIKit.UIGraphicsEndPDFContext
import platform.UIKit.UIImage
import platform.UIKit.drawAtPoint
import platform.UIKit.sizeWithAttributes
import platform.darwin.NSObject

@OptIn(ExperimentalForeignApi::class)
internal actual object PdfReceiptGenerator {

    actual fun generateAndDownload(
        receiptData: ReceiptData,
        context : Any?,
        onResult: (success: Boolean, message: String) -> Unit,
    ) {
        val pdfData = NSMutableData()

        // A4 page
        UIGraphicsBeginPDFContextToData(pdfData, CGRectMake(0.0, 0.0, 595.0, 842.0), null)
        UIGraphicsBeginPDFPage()

        drawReceiptPage(receiptData)

        UIGraphicsEndPDFContext()

        // Write to temp directory
        val fileName = "receipt_${receiptData.transactionId}.pdf"
        val filePath = "${NSTemporaryDirectory()}$fileName"
        val fileURL  = NSURL.fileURLWithPath(filePath)

        if (!pdfData.writeToURL(fileURL, atomically = true)) {
            onResult(false, "Failed to write receipt PDF to temp directory.")
            return
        }

        // The temp directory isn't visible in the Files app, so ask the shopper where to save it
        var presenter = UIApplication.sharedApplication.keyWindow?.rootViewController
        // The SDK may itself be presented modally, and only the top controller can present
        while (presenter?.presentedViewController != null) {
            presenter = presenter.presentedViewController
        }
        if (presenter == null) {
            onResult(false, "Could not obtain root view controller.")
            return
        }

        val delegate = ReceiptExportDelegate(onResult)
        // UIKit holds the delegate weakly, so keep it alive until the picker closes
        exportDelegate = delegate
        val picker = UIDocumentPickerViewController(forExportingURLs = listOf(fileURL), asCopy = true)
        picker.delegate = delegate
        presenter.presentViewController(picker, animated = true, completion = null)
    }

    private var exportDelegate: ReceiptExportDelegate? = null

    // -------------------------------------------------------------------------
    // Drawing helpers (uses UIKit string-drawing extensions available in K/N)
    // -------------------------------------------------------------------------

    // Layout, sizes and colours mirror drawReceiptPage in PaymentSuccessful.android.kt
    private val green = UIColor(red = 0x01 / 255.0, green = 0x99 / 255.0, blue = 0x39 / 255.0, alpha = 1.0)
    private val darkGray = UIColor(red = 0x44 / 255.0, green = 0x44 / 255.0, blue = 0x44 / 255.0, alpha = 1.0)
    private val lightGray = UIColor(red = 0.8, green = 0.8, blue = 0.8, alpha = 1.0)

    private const val PAGE_WIDTH = 595.0
    private const val PAGE_HEIGHT = 842.0
    private const val MARGIN = 50.0
    private const val VALUE_GAP = 16.0
    private const val VALUE_LINE_HEIGHT = 18.0

    private class TextStyle(color: UIColor, size: Double, bold: Boolean = false) {
        val font: UIFont = if (bold) UIFont.boldSystemFontOfSize(size) else UIFont.systemFontOfSize(size)
        val attrs: Map<Any?, *> = mapOf(
            NSFontAttributeName to font,
            NSForegroundColorAttributeName to color,
        )
    }

    private fun drawReceiptPage(data: ReceiptData) {
        val titleStyle = TextStyle(green, 22.0, bold = true)
        val labelStyle = TextStyle(darkGray, 14.0)
        val valueStyle = TextStyle(UIColor.blackColor, 14.0, bold = true)
        val totalStyle = TextStyle(UIColor.blackColor, 16.0, bold = true)

        val right = PAGE_WIDTH - MARGIN
        var y = 70.0

        drawText("Payment Receipt", x = MARGIN, baseline = y, style = titleStyle)
        y += 10.0

        drawDivider(y)
        y += 28.0

        val rows = listOfNotNull(
            ("Merchant Name" to data.merchantName).takeIf { data.merchantName.isNotBlank() },
            "Transaction ID" to data.transactionId,
            ("Order ID"      to data.orderId).takeIf { data.orderId.isNotBlank() },
            "Status" to data.status,
            "Date"           to data.date,
            "Time"           to data.time,
            "Payment Method" to data.paymentMethod,
            ("Product Name" to data.productName).takeIf { data.productName.isNotBlank() }
        )
        // Each value sits on one line (ellipsized if too wide); product names get one line each
        val labelColumnWidth = rows.maxOfOrNull { measureText(it.first, labelStyle) } ?: 0.0
        val valueMaxWidth = right - MARGIN - labelColumnWidth - VALUE_GAP
        for ((label, value) in rows) {
            drawText(label, x = MARGIN, baseline = y, style = labelStyle)
            val rawLines = if (label == PRODUCT_NAME_LABEL) productNameLines(value) else listOf(value)
            val valueLines = rawLines.map { ellipsize(it, valueMaxWidth) { s -> measureText(s, valueStyle) } }
            valueLines.forEachIndexed { index, line ->
                drawText(
                    line,
                    x = right - measureText(line, valueStyle),
                    baseline = y + index * VALUE_LINE_HEIGHT,
                    style = valueStyle
                )
            }
            y += 34.0 + (valueLines.size - 1) * VALUE_LINE_HEIGHT
        }

        y += 6.0
        drawDivider(y)
        y += 30.0

        drawText("Total", x = MARGIN, baseline = y, style = totalStyle)
        val totalText = "${data.currencyCode} ${data.formattedAmount}"
        drawText(totalText, x = right - measureText(totalText, totalStyle), baseline = y, style = totalStyle)
        y += 12.0

        drawDivider(y)

        // ── "Secured by BoxPay" footer ─────────────────────────────────────────
        drawBoxPayFooter()
    }

    private fun drawBoxPayFooter() {
        val logo = loadSplashIcon() ?: return

        val footerY = PAGE_HEIGHT - 44.0
        val iconSize = 100.0
        val iconGap = 2.0

        val x = (PAGE_WIDTH - (iconSize + iconGap)) / 2.0
        logo.drawInRect(CGRectMake(x, footerY - iconSize + 2.0, iconSize, iconSize))
    }

    /** The logo ships with the SDK's Compose resources, not with the host app's own images. */
    @OptIn(ExperimentalResourceApi::class)
    private fun loadSplashIcon(): UIImage? = runCatching {
        val path = NSURL.URLWithString(Res.getUri("drawable/splash-icon.png"))?.path
        path?.let { UIImage.imageWithContentsOfFile(it) }
    }.getOrNull()

    private fun drawDivider(y: Double) {
        val path = UIBezierPath()
        path.moveToPoint(CGPointMake(MARGIN, y))
        path.addLineToPoint(CGPointMake(PAGE_WIDTH - MARGIN, y))
        path.lineWidth = 1.0
        lightGray.setStroke()
        path.stroke()
    }

    /**
     * Returns the rendered width of [text] in [style] using UIKit sizing.
     */
    private fun measureText(text: String, style: TextStyle): Double {
        val nsStr = text as platform.Foundation.NSString
        val size  = nsStr.sizeWithAttributes(style.attrs)
        return size.useContents { width }
    }

    /**
     * Draws [text] with its baseline at [baseline], as Android's Canvas does. UIKit draws from
     * the top of the line, so the font's ascender is taken off.
     */
    private fun drawText(text: String, x: Double, baseline: Double, style: TextStyle) {
        (text as platform.Foundation.NSString).drawAtPoint(
            CGPointMake(x, baseline - style.font.ascender),
            withAttributes = style.attrs,
        )
    }
}

private class ReceiptExportDelegate(
    private val onResult: (success: Boolean, message: String) -> Unit,
) : NSObject(), UIDocumentPickerDelegateProtocol {

    override fun documentPicker(controller: UIDocumentPickerViewController, didPickDocumentsAtURLs: List<*>) {
        onResult(true, "Receipt saved.")
    }

    override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) {
        onResult(false, "Download cancelled.")
    }
}
