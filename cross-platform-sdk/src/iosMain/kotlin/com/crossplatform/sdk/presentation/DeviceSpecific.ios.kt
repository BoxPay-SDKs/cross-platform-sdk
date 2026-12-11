package com.crossplatform.sdk.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import com.crossplatform.sdk.data.model.BrowserData
import com.crossplatform.sdk.data.model.DeviceDetails
import com.crossplatform.sdk.domain.model.AppLifecycleState
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.Foundation.NSCalendar
import platform.Foundation.NSCalendarUnitMonth
import platform.Foundation.NSCalendarUnitYear
import platform.Foundation.NSDate
import platform.UIKit.UIScreen
import platform.UIKit.UIDevice
import platform.Foundation.NSTimeZone
import platform.Foundation.NSLocale
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSURL
import platform.Foundation.currentLocale
import platform.Foundation.languageCode
import platform.Foundation.localTimeZone
import platform.Foundation.secondsFromGMT
import platform.Foundation.timeIntervalSince1970
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationDidBecomeActiveNotification
import platform.UIKit.UIApplicationDidEnterBackgroundNotification
import platform.UIKit.UIApplicationWillResignActiveNotification
import platform.UIKit.UIUserInterfaceIdiomPad
import kotlin.collections.component1
import kotlin.collections.component2
import androidx.compose.ui.graphics.ImageBitmap
import com.crossplatform.sdk.domain.handler.AffirmExpressCheckoutConfig
import com.crossplatform.sdk.domain.handler.ApplePayCapability
import com.crossplatform.sdk.domain.handler.ApplePayNetwork
import com.crossplatform.sdk.domain.handler.applePayCapabilitiesFor
import com.crossplatform.sdk.domain.handler.applePayNetworksFor
import com.crossplatform.sdk.domain.handler.firstNonBlank
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.crossplatform.sdk.domain.handler.ApplePayExpressCheckoutConfig
import com.crossplatform.sdk.domain.handler.ExpressCheckoutPaymentHandler
import com.crossplatform.sdk.domain.handler.ExpressCheckoutPaymentRequest
import com.crossplatform.sdk.domain.handler.ExpressCheckoutPaymentResult
import com.crossplatform.sdk.domain.handler.GooglePayExpressCheckoutConfig
import com.crossplatform.sdk.domain.handler.RevolutPayExpressCheckoutConfig
import com.crossplatform.sdk.domain.model.CardEncryption
import com.crossplatform.sdk.payments.AffirmBridgeRegistry
import com.crossplatform.sdk.payments.AffirmExecutorItem
import com.crossplatform.sdk.payments.ApplePayConfiguration
import com.crossplatform.sdk.payments.RevolutPayBridgeRegistry
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.addressOf
import dev.whyoleg.cryptography.*
import dev.whyoleg.cryptography.algorithms.symmetric.AES
import kotlinx.cinterop.*
import platform.Foundation.*
import platform.Security.*
import kotlinx.cinterop.refTo
import kotlinx.cinterop.usePinned
import org.jetbrains.skia.Image
import platform.CoreFoundation.CFDataRef
import platform.CoreFoundation.CFDictionaryAddValue
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFErrorRefVar
import platform.PassKit.PKMerchantCapability3DS
import platform.PassKit.PKMerchantCapabilityCredit
import platform.PassKit.PKMerchantCapabilityDebit
import platform.PassKit.PKMerchantCapabilityEMV
import platform.PassKit.PKPayment
import platform.PassKit.PKPaymentAuthorizationController
import platform.PassKit.PKPaymentAuthorizationControllerDelegateProtocol
import platform.PassKit.PKPaymentAuthorizationResult
import platform.PassKit.PKPaymentAuthorizationStatus
import platform.PassKit.PKPaymentNetworkAmex
import platform.PassKit.PKPaymentNetworkDiscover
import platform.PassKit.PKPaymentNetworkJCB
import platform.PassKit.PKPaymentNetworkMaestro
import platform.PassKit.PKPaymentNetworkMasterCard
import platform.PassKit.PKPaymentNetworkVisa
import platform.PassKit.PKPaymentRequest
import platform.PassKit.PKPaymentSummaryItem
import platform.UIKit.UIImage
import platform.UIKit.UIImageWriteToSavedPhotosAlbum
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import kotlin.math.roundToLong
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

internal actual fun getDeviceDetails(): DeviceDetails {
    return DeviceDetails(
        browser = "ios",
        platformVersion = UIDevice.currentDevice.systemVersion,
        deviceType = "Phone",
        deviceName = "iOS Device",
        deviceBrandName = "Apple"
    )
}

@OptIn(ExperimentalForeignApi::class)
internal actual fun getBrowserData(): BrowserData {
    return BrowserData(
        screenHeight = UIScreen.mainScreen.bounds.useContents {
            size.height.toInt().toString()
        },
        screenWidth = UIScreen.mainScreen.bounds.useContents {
            size.width.toInt().toString()
        },
        acceptHeader = "application/json",
        userAgentHeader = getRealUserAgent(),
        browserLanguage = NSLocale.currentLocale.languageCode ,
        ipAddress = "null",
        colorDepth = 24,
        javaEnabled = true,
        timeZoneOffSet = NSTimeZone.localTimeZone.secondsFromGMT.toInt() / 60,
        packageId = "com.boxpay.checkout.sdk"
    )
}

private fun getRealUserAgent(): String {
    val device = UIDevice.currentDevice
    val systemName = device.systemName      // "iPhone OS"
    val systemVersion = device.systemVersion.replace(".", "_")  // "17_0"
    val model = if (device.userInterfaceIdiom == UIUserInterfaceIdiomPad)
        "iPad" else "iPhone"

    return "Mozilla/5.0 ($model; CPU $systemName $systemVersion like Mac OS X) " +
            "AppleWebKit/605.1.15 (KHTML, like Gecko) Mobile/15E148"
}

actual fun getInstalledUpiApps(context: Any?): List<Pair<String, String>> {
    // friendly name -> candidate schemes; any hit means installed
    val knownUpiSchemes: Map<String, List<String>> = mapOf(
        "gpay"       to listOf("tez://", "gpay://"),
        "phonepe"    to listOf("phonepe://", "ppe://"),
        "paytm"      to listOf("paytmmp://", "paytm://"),
        "bhim"       to listOf("bhim://"),
        "amazon_pay" to listOf("amazonpay://"),
        "mobikwik"   to listOf("mobikwik://"),
        "bharatpe"   to listOf("postpe://"),
        "jupiter"    to listOf("jupiter://"),
        "pop"        to listOf("popclubapp://"),
    )

    return knownUpiSchemes.mapNotNull { (alias, schemes) ->
        val matchedScheme = schemes.firstOrNull { scheme ->
            val nsUrl = NSURL.URLWithString(scheme)
            nsUrl != null && UIApplication.sharedApplication.canOpenURL(nsUrl)
        }
        matchedScheme?.let { alias to it }
    }
}

@Composable
internal actual fun getPlatformContext(): Any? {
    return null
}

internal actual fun currentTimeMillis(): Long {
    return (NSDate().timeIntervalSince1970 * 1000).toLong()
}

internal actual fun currentYear(): Int {
    val components = NSCalendar.currentCalendar.components(
        NSCalendarUnitYear, NSDate()
    )
    return (components.year % 100).toInt()
}

internal actual fun currentMonth(): Int {
    val components = NSCalendar.currentCalendar.components(
        NSCalendarUnitMonth, NSDate()
    )
    return components.month.toInt()
}

internal actual fun launchUpiIntent(url: String, onFailure: (Throwable) -> Unit, onSuccess: () -> Unit) {
    val nsUrl = NSURL.URLWithString(url)
        ?: run {
            onFailure(IllegalArgumentException("Could not create NSURL from: $url"))
            return
        }

    val app = UIApplication.sharedApplication

    // canOpenURL requires the scheme declared in LSApplicationQueriesSchemes
    if (!app.canOpenURL(nsUrl)) {
        onFailure(IllegalStateException("No UPI app found to handle URL: $url"))
        return
    }

    // iOS 10+ async API
    app.openURL(
        url       = nsUrl,
        options   = emptyMap<Any?, Any>(),
        completionHandler = { success ->
            if (!success) {
                onFailure(IllegalStateException("openURL returned false for: $url"))
            } else {
                onSuccess()
            }
        }
    )
}

internal actual class AppLifecycleObserver actual constructor(private val onStateChange: (AppLifecycleState) -> Unit) {
    private val center = NSNotificationCenter.defaultCenter
    private val tokens = mutableListOf<Any>()

    actual fun start() {
        tokens += center.addObserverForName(
            name   = UIApplicationDidBecomeActiveNotification,
            `object` = null,
            queue  = NSOperationQueue.mainQueue,
            usingBlock = { _ -> onStateChange(AppLifecycleState.Foreground) }
        )
        tokens += center.addObserverForName(
            name   = UIApplicationDidEnterBackgroundNotification,
            `object` = null,
            queue  = NSOperationQueue.mainQueue,
            usingBlock = { _ -> onStateChange(AppLifecycleState.Background) }
        )
        tokens += center.addObserverForName(
            name   = UIApplicationWillResignActiveNotification,
            `object` = null,
            queue  = NSOperationQueue.mainQueue,
            usingBlock = { _ -> onStateChange(AppLifecycleState.Inactive) }
        )
    }

    actual fun stop() {
        tokens.forEach { center.removeObserver(it) }
        tokens.clear()
    }
}

@Composable
internal actual fun BackHandler(onBack: () -> Unit) {
    // No-op on iOS — back is handled via UI button only
}

internal actual fun isTabletDevice(): Boolean {
    return UIDevice.currentDevice.userInterfaceIdiom == UIUserInterfaceIdiomPad
}

@OptIn(ExperimentalEncodingApi::class, ExperimentalForeignApi::class, BetaInteropApi::class)
internal actual fun base64ToImageBitmap(base64: String): ImageBitmap {
    // Strip data URI prefix if present — same as Android's substringAfter("base64,")
    val cleanBase64 = base64.substringAfter("base64,", base64)

    // Decode base64 → raw bytes — same kotlin stdlib Base64 as Android
    val bytes = Base64.decode(cleanBase64)

    // Feed raw bytes into Skia (the rendering engine behind CMP on iOS)
    // Skia handles PNG / JPEG / WebP automatically — same formats Android's BitmapFactory supports
    val image = bytes.usePinned { pinned ->
        // NSData wraps the raw bytes without copying — efficient
        val nsData = NSData.create(bytes = pinned.addressOf(0), length = bytes.size.toULong())
        // Skia decodes from the raw encoded bytes directly
        Image.makeFromEncoded(
            bytes = ByteArray(nsData.length.toInt()).also { out ->
                out.usePinned { outPinned ->
                    platform.posix.memcpy(outPinned.addressOf(0), nsData.bytes, nsData.length)
                }
            }
        )
    }

    return image.toComposeImageBitmap()
}

// iosMain
@Composable
internal actual fun rememberExpressCheckoutPaymentHandler(isTestEnv : Boolean): ExpressCheckoutPaymentHandler {
    return remember { IosPaymentHandler() }
}

internal class IosPaymentHandler() : ExpressCheckoutPaymentHandler {

    // PassKit holds its delegate weakly, so keep both alive until the sheet closes.
    private companion object {
        // Lets a host app set its merchant ID without code; see README.md.
        const val MERCHANT_IDENTIFIER_PLIST_KEY = "BoxPayApplePayMerchantIdentifier"

        var activeController: PKPaymentAuthorizationController? = null
        var activeDelegate: PaymentDelegate? = null
    }

    override fun isApplePayAvailable() =
        PKPaymentAuthorizationController.canMakePayments()

    override suspend fun isGooglePayAvailable(config: GooglePayExpressCheckoutConfig) = false

    override fun isRevolutPayAvailable(): Boolean = true
    // true only once the host app has registered an AffirmExecutor -- see
    // AffirmExecutor.kt for the Swift-side integration sketch.
    override fun isAffirmAvailable(): Boolean = AffirmBridgeRegistry.executor != null

    override fun launchApplePay(
        request: ExpressCheckoutPaymentRequest,
        config: ApplePayExpressCheckoutConfig,
        onResult: (ExpressCheckoutPaymentResult) -> Unit
    ) {
        // A sheet is already open. Answer anyway so the caller's loader does not stay up.
        if (activeController != null) return onResult(ExpressCheckoutPaymentResult.Cancelled)

        val identifier = firstNonBlank(
            config.merchantIdentifier,
            ApplePayConfiguration.merchantIdentifier,
            NSBundle.mainBundle.objectForInfoDictionaryKey(MERCHANT_IDENTIFIER_PLIST_KEY) as? String
        ) ?: return unavailable("Apple Pay merchant identifier is not configured", onResult)
        val country = firstNonBlank(config.countryCode, request.countryCode)
            ?: return unavailable("Apple Pay country code is missing", onResult)

        val totalLabel = config.merchantName.ifBlank { request.totalLabel }
        val pkRequest = PKPaymentRequest().apply {
            merchantIdentifier = identifier
            supportedNetworks = applePayNetworks(config.supportedNetworks)
            merchantCapabilities = applePayCapabilities(config.merchantCapabilities)
            countryCode = country
            currencyCode = request.currencyCode
            // The last summary item is the total that is charged.
            paymentSummaryItems = request.lineItems.map { summaryItem(it.label, it.amount) } +
                summaryItem(totalLabel, request.amount)
        }

        val controller = PKPaymentAuthorizationController(pkRequest)
        val delegate = PaymentDelegate(
            onFinish = { result ->
                activeController = null
                activeDelegate = null
                onResult(result)
            }
        )
        activeController = controller
        activeDelegate = delegate
        controller.delegate = delegate
        controller.presentWithCompletion { presented ->
            if (!presented) {
                dispatch_async(dispatch_get_main_queue()) {
                    activeController = null
                    activeDelegate = null
                    unavailable("Could not present Apple Pay sheet", onResult)
                }
            }
        }
    }

    private fun unavailable(reason: String, onResult: (ExpressCheckoutPaymentResult) -> Unit) {
        NSLog("BoxPay: $reason")
        onResult(ExpressCheckoutPaymentResult.Failure(reason, canUseAnotherMethod = true))
    }

    private fun summaryItem(label: String, amount: Double) =
        PKPaymentSummaryItem.summaryItemWithLabel(
            label = label,
            // up to 3 decimals, which drops floating point noise such as 11.200000000000001
            amount = NSDecimalNumber(string = ((amount * 1000).roundToLong() / 1000.0).toString())
        )

    // 3DS is mandatory; the others are added when the session asks for them.
    private fun applePayCapabilities(names: List<String>) =
        applePayCapabilitiesFor(names).fold(PKMerchantCapability3DS) { capabilities, capability ->
            capabilities or when (capability) {
                ApplePayCapability.EMV -> PKMerchantCapabilityEMV
                ApplePayCapability.CREDIT -> PKMerchantCapabilityCredit
                ApplePayCapability.DEBIT -> PKMerchantCapabilityDebit
            }
        }

    private fun applePayNetworks(names: List<String>) =
        applePayNetworksFor(names).map {
            when (it) {
                ApplePayNetwork.VISA -> PKPaymentNetworkVisa
                ApplePayNetwork.MASTERCARD -> PKPaymentNetworkMasterCard
                ApplePayNetwork.AMEX -> PKPaymentNetworkAmex
                ApplePayNetwork.DISCOVER -> PKPaymentNetworkDiscover
                ApplePayNetwork.JCB -> PKPaymentNetworkJCB
                ApplePayNetwork.MAESTRO -> PKPaymentNetworkMaestro
            }
        }

    override fun launchAffirm(
        request: ExpressCheckoutPaymentRequest,
        config: AffirmExpressCheckoutConfig,
        isSandbox: Boolean,
        onResult: (ExpressCheckoutPaymentResult) -> Unit
    ) {
        val executor = AffirmBridgeRegistry.executor
            ?: return onResult(ExpressCheckoutPaymentResult.Failure("AffirmExecutor not registered"))

        executor.launch(
            publicKey = config.publicKey,
            merchantName = config.merchantName,
            items = config.items.map {
                AffirmExecutorItem(
                    name = it.name,
                    sku = it.sku,
                    unitPrice = it.unitPrice,
                    quantity = it.quantity
                )
            },
            shippingAmount = config.shippingAmount,
            taxAmount = config.taxAmount,
            totalAmount = request.amount,
            isSandbox = isSandbox
        ) { success, checkoutToken, error ->
            onResult(
                if (success) ExpressCheckoutPaymentResult.Success(checkoutToken = checkoutToken)
                else ExpressCheckoutPaymentResult.Failure(error ?: "Unknown error")
            )
        }
    }

    override fun launchGooglePay(
        request: ExpressCheckoutPaymentRequest,
        config: GooglePayExpressCheckoutConfig,
        onResult: (ExpressCheckoutPaymentResult) -> Unit
    ) = onResult(ExpressCheckoutPaymentResult.Failure("Google Pay unavailable on iOS"))

    override fun launchRevolutPay(
        request: ExpressCheckoutPaymentRequest,
        config: RevolutPayExpressCheckoutConfig,
        isSandbox: Boolean,
        onResult: (ExpressCheckoutPaymentResult) -> Unit
    ) {
        val executor = RevolutPayBridgeRegistry.executor
            ?: return onResult(ExpressCheckoutPaymentResult.Failure("RevolutPayExecutor not registered"))

        executor.launch(
            orderToken = config.orderToken,
            merchantPublicKey = config.merchantPublicKey,
            isSandbox = isSandbox
        ) { success, error ->
            onResult(
                if (success) ExpressCheckoutPaymentResult.Success()
                else ExpressCheckoutPaymentResult.Failure(error ?: "Unknown error")
            )
        }
    }
}
private class PaymentDelegate(
    private val onFinish: (ExpressCheckoutPaymentResult) -> Unit
) : NSObject(), PKPaymentAuthorizationControllerDelegateProtocol {

    // Stays Cancelled unless the shopper authorizes the payment.
    private var result: ExpressCheckoutPaymentResult = ExpressCheckoutPaymentResult.Cancelled

    override fun paymentAuthorizationController(
        controller: PKPaymentAuthorizationController,
        didAuthorizePayment: PKPayment,
        handler: (PKPaymentAuthorizationResult?) -> Unit
    ) {
        val token = didAuthorizePayment.token.paymentData.toByteArray().decodeToString()
        // paymentData is empty on the simulator
        val hasToken = token.isNotBlank()
        if (!hasToken) NSLog("BoxPay: Apple Pay token is empty. Expected on the Simulator; use a real device.")
        result = if (hasToken) ExpressCheckoutPaymentResult.Success(applePayToken = token)
        else ExpressCheckoutPaymentResult.Failure("Apple Pay returned an empty payment token")

        handler(
            PKPaymentAuthorizationResult(
                status = if (hasToken) PKPaymentAuthorizationStatus.PKPaymentAuthorizationStatusSuccess
                else PKPaymentAuthorizationStatus.PKPaymentAuthorizationStatusFailure,
                errors = null
            )
        )
    }

    override fun paymentAuthorizationControllerDidFinish(controller: PKPaymentAuthorizationController) {
        controller.dismissWithCompletion {
            dispatch_async(dispatch_get_main_queue()) { onFinish(result) }
        }
    }
}

internal actual fun formatAmount(
    amount: Double,
    minDecimals: Int,
    maxDecimals: Int
): String {
    val formatter = NSNumberFormatter().apply {
        numberStyle = 1uL
        locale = NSLocale.currentLocale
        minimumFractionDigits = minDecimals.toULong()
        maximumFractionDigits = maxDecimals.toULong()
    }
    return formatter.stringFromNumber(NSNumber(amount)) ?: amount.toString()
}

// iosMain
internal actual class QrImageSaver {
    @OptIn(ExperimentalForeignApi::class)
    actual suspend fun saveBase64Image(base64: String, fileName: String): Result<Unit> =
        runCatching {
            val cleanBase64 = base64.substringAfter(",", base64)
            val nsData = NSData.create(
                base64EncodedString = cleanBase64,
                options = 0u
            ) ?: error("Invalid base64 data")

            val uiImage = UIImage(data = nsData) ?: error("Could not decode image")

            UIImageWriteToSavedPhotosAlbum(uiImage, null, null, null)
        }
}

@Composable
internal actual fun rememberQrImageSaver(): QrImageSaver = remember { QrImageSaver() }

@Composable
internal actual fun GooglePayButton(
    onClick: () -> Unit,
    modifier: Modifier,
    config: GooglePayExpressCheckoutConfig
) {
    // no operation in iOS
}

internal actual object LocalAppLocale {
    private const val LANG_KEY = "AppleLanguages"
    private val Default = (NSLocale.preferredLanguages.firstOrNull() as? String) ?: "en"
    private val LocalCompositionLocale = staticCompositionLocalOf { Default }

    actual val current: String
        @Composable get() = LocalCompositionLocale.current

    @Composable
    actual infix fun provides(value: String?): ProvidedValue<*> {
        val newLocale = value ?: Default
        if (value == null) {
            NSUserDefaults.standardUserDefaults.removeObjectForKey(LANG_KEY)
        } else {
            NSUserDefaults.standardUserDefaults.setObject(listOf(newLocale), LANG_KEY)
        }
        return LocalCompositionLocale.provides(newLocale)
    }
}

@OptIn(ExperimentalForeignApi::class)
internal actual fun generateSecureRandomBytes(length: Int): ByteArray {
    val bytes = ByteArray(length)
    SecRandomCopyBytes(kSecRandomDefault, length.toULong(), bytes.refTo(0))
    return bytes
}

// changes fixed for encryption
@OptIn(ExperimentalForeignApi::class)
internal actual suspend fun encryptCardData(
    encryptionKey: String,
    algo: String,
    keyId: String,
    fingerprint: String,
    cardDetails: CardEncryption
): String {
    // 1. Card JSON
    val cardJson = """{"number":"${cardDetails.number.replace(" ", "")}","expiry_month":"${cardDetails.expiryMonth}","expiry_year":"${cardDetails.expiryYear}","holder_name":"${cardDetails.holderName}","cvv":"${cardDetails.cvv}"}"""

    // 2. JWE protected header
    val headerJson = """{"alg":"RSA-OAEP-256","enc":"A128GCM","kid":"$keyId","x5t#S256":"$fingerprint"}"""
    val headerB64 = base64UrlEncode(headerJson.encodeToByteArray())

    // 3. Decode public key — mirrors web's /\s/g + atob()
    val cleaned = encryptionKey.replace("\\s".toRegex(), "")
    val keyNSData = NSData.create(
        base64EncodedString = cleaned,
        options = NSDataBase64DecodingIgnoreUnknownCharacters
    ) ?: error("Failed to decode public key")

    // 4. Import SPKI RSA key — mirrors web's importKey("spki")
    val rsaKey = memScoped {
        val error = alloc<CFErrorRefVar>()
        val attributes = CFDictionaryCreateMutable(null, 2, null, null).also {
            CFDictionaryAddValue(it, kSecAttrKeyType, kSecAttrKeyTypeRSA)
            CFDictionaryAddValue(it, kSecAttrKeyClass, kSecAttrKeyClassPublic)
        }
        SecKeyCreateWithData(keyNSData as CFDataRef, attributes, error.ptr)
            ?: error("Failed to import RSA public key")
    }

    // 5. Generate 128-bit CEK
    val cek = ByteArray(16)
    SecRandomCopyBytes(kSecRandomDefault, cek.size.convert(), cek.refTo(0))

    // 6. RSA-OAEP-256 wrap CEK
    val encryptedCek = memScoped {
        val error = alloc<CFErrorRefVar>()
        val encrypted = SecKeyCreateEncryptedData(
            rsaKey,
            kSecKeyAlgorithmRSAEncryptionOAEPSHA256,
            cek.toNSData() as CFDataRef,
            error.ptr
        ) ?: error("RSA-OAEP-256 encryption failed")
        (encrypted as NSData).toByteArray()
    }
    val encryptedCekB64 = base64UrlEncode(encryptedCek)

    // 7. Generate 96-bit IV
    val iv = ByteArray(12)
    SecRandomCopyBytes(kSecRandomDefault, iv.size.convert(), iv.refTo(0))
    val ivB64 = base64UrlEncode(iv)

    // 8. AES-128-GCM via krypto — no Swift, no CCCryptorGCM
    val aad = headerB64.encodeToByteArray()
    val plaintext = cardJson.encodeToByteArray()
    val (ciphertext, authTag) = aesGcmEncrypt(
        key       = cek,
        plaintext = plaintext,
        aad       = aad
    )

    val ciphertextB64 = base64UrlEncode(ciphertext)
    val authTagB64    = base64UrlEncode(authTag)

    // 9. JWE compact serialization
    return "$headerB64.$encryptedCekB64.$ivB64.$ciphertextB64.$authTagB64"
}

private suspend fun aesGcmEncrypt(
    key: ByteArray,
    plaintext: ByteArray,
    aad: ByteArray
): Triple<ByteArray, ByteArray, ByteArray> {
    val provider = CryptographyProvider.Default
    val aesGcm   = provider.get(AES.GCM)

    val secretKey = aesGcm.keyDecoder().decodeFrom(AES.Key.Format.RAW, key)
    val cipher    = secretKey.cipher()

    // output = nonce (12 bytes) + ciphertext + tag (16 bytes)
    val output = cipher.encrypt(
        plaintextInput  = plaintext,
        associatedData  = aad
    )

    val iv         = output.copyOfRange(0, 12)
    val ciphertext = output.copyOfRange(12, output.size - 16)
    val authTag    = output.copyOfRange(output.size - 16, output.size)

    return Triple(iv, ciphertext, authTag)
}

// ── Utilities ─────────────────────────────────────────────────────────────

@OptIn(ExperimentalForeignApi::class)
private fun ByteArray.toNSData(): NSData = usePinned { pinned ->
    NSData.create(bytes = pinned.addressOf(0), length = size.convert())
}

@OptIn(ExperimentalForeignApi::class)
private fun NSData.toByteArray(): ByteArray {
    if (length.toInt() == 0) return ByteArray(0)
    val result = ByteArray(length.toInt())
    result.usePinned { pinned ->
        platform.posix.memcpy(pinned.addressOf(0), bytes, length)
    }
    return result
}

private fun base64UrlEncode(bytes: ByteArray): String =
    bytes.toNSData()
        .base64EncodedStringWithOptions(0u)
        .replace("+", "-")
        .replace("/", "_")
        .trimEnd('=')