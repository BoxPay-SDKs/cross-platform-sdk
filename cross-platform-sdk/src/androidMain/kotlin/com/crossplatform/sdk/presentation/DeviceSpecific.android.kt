package com.crossplatform.sdk.presentation

import com.google.pay.button.PayButton
import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import com.crossplatform.sdk.data.model.BrowserData
import android.content.res.Resources
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Environment
import android.os.LocaleList
import android.provider.MediaStore
import android.util.DisplayMetrics
import android.webkit.WebSettings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.crossplatform.sdk.data.model.DeviceDetails
import java.util.TimeZone
import androidx.core.net.toUri
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.crossplatform.sdk.data.model.AllowedPaymentMethods
import com.crossplatform.sdk.data.model.GooglePayExpressCheckoutResponse
import com.crossplatform.sdk.domain.handler.AffirmExpressCheckoutConfig
import com.crossplatform.sdk.domain.handler.ApplePayExpressCheckoutConfig
import com.crossplatform.sdk.domain.handler.ExpressCheckoutPaymentHandler
import com.crossplatform.sdk.domain.handler.ExpressCheckoutPaymentRequest
import com.crossplatform.sdk.domain.handler.ExpressCheckoutPaymentResult
import com.crossplatform.sdk.domain.handler.GooglePayExpressCheckoutConfig
import com.crossplatform.sdk.domain.handler.RevolutPayExpressCheckoutConfig
import com.crossplatform.sdk.domain.model.AppLifecycleState
import com.crossplatform.sdk.domain.model.CardEncryption
import com.crossplatform.sdk.payments.AffirmSDK
import com.crossplatform.sdk.payments.RevolutPaySDK
import com.crossplatform.sdk.payments.RevolutPaySupport
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.tasks.Task
import com.google.android.gms.wallet.IsReadyToPayRequest
import com.google.android.gms.wallet.PaymentData
import com.google.android.gms.wallet.PaymentDataRequest
import com.google.android.gms.wallet.PaymentsClient
import com.google.android.gms.wallet.Wallet
import com.google.android.gms.wallet.WalletConstants
import com.google.android.gms.wallet.contract.TaskResultContracts
import com.google.pay.button.ButtonTheme
import com.google.pay.button.ButtonType
import com.nimbusds.jose.*
import com.nimbusds.jose.JWEHeader
import com.nimbusds.jose.crypto.RSAEncrypter
import com.nimbusds.jose.jwk.RSAKey
import com.nimbusds.jose.util.Base64URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.security.SecureRandom
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi


lateinit var appContext: Context
internal actual fun getDeviceDetails(): DeviceDetails {
    return DeviceDetails(
        browser = "android",
        platformVersion = Build.VERSION.SDK_INT.toString(),
        deviceType = "Phone",
        deviceName = "Android Device",
        deviceBrandName = Build.BRAND
    )
}

internal actual fun getBrowserData(): BrowserData {
    val metrics = Resources.getSystem().displayMetrics
    return BrowserData(
        screenHeight = metrics.heightPixels.toString(),
        screenWidth = metrics.widthPixels.toString(),
        acceptHeader = "application/json",
        userAgentHeader = getUserAgent(),
        browserLanguage = getDeviceLanguage(),
        ipAddress = getLocalIpAddress() ?: "null",
        colorDepth = getColorDepth(metrics),
        javaEnabled = true,
        timeZoneOffSet = TimeZone.getDefault().rawOffset / 60000,
        packageId = "com.boxpay.checkout.sdk"
    )
}

/** Returns the WebView user-agent string (real device UA). */
private fun getUserAgent(): String {
    return try {
        WebSettings.getDefaultUserAgent(appContext.applicationContext)
    } catch (e: Exception) {
        // Fallback: build it manually
        "Mozilla/5.0 (Linux; Android ${Build.VERSION.RELEASE}; ${Build.MODEL}) " +
                "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
    }
}

/** Returns locale in BCP-47 format, e.g. "en-US". */
private fun getDeviceLanguage(): String {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        val locale = Resources.getSystem().configuration.locales[0]
        locale.toLanguageTag()          // e.g. "en-US"
    } else {
        @Suppress("DEPRECATION")
        val locale = Resources.getSystem().configuration.locale
        "${locale.language}-${locale.country}"  // e.g. "en-US"
    }
}

/** Returns the device's local IPv4 address (Wi-Fi or mobile data). */
private fun getLocalIpAddress(): String? {
    return try {
        NetworkInterface.getNetworkInterfaces()
            ?.toList()
            ?.flatMap { it.inetAddresses.toList() }
            ?.firstOrNull { addr ->
                !addr.isLoopbackAddress && addr is Inet4Address
            }
            ?.hostAddress
    } catch (e: Exception) {
        null
    }
}

/**
 * Color depth from screen pixel format.
 * Most modern Android screens are RGBA_8888 → 24-bit color (alpha excluded).
 */
private fun getColorDepth(metrics: DisplayMetrics): Int {
    return when (metrics.densityDpi) {
        else -> 24
    }
}

actual fun getInstalledUpiApps(context: Any?): List<Pair<String, String>> {
    try {
        val knownUpiPackages: Map<String, String> = mapOf(
            "gpay"       to "com.google.android.apps.nbu.paisa.user",
            "paytm"      to "net.one97.paytm",
            "phonepe"    to "com.phonepe.app",
            "bhim"       to "in.org.npci.upiapp",
            "amazon_pay" to "in.amazon.mShop.android.shopping",
            "mobikwik"   to "com.mobikwik_new",
            "bharatpe"   to "com.postpe.app",     // consumer app
            "jupiter"    to "money.jupiter",
            "pop"        to "com.popclub.android",
        )
        val pm = (context as Context).packageManager

        // Step 1: Intent discovery — use upi://pay so host-specific filters are matched too
        val upiIntent = Intent(Intent.ACTION_VIEW, "upi://pay".toUri())
        val intentDiscovered: Set<String> = pm
            .queryIntentActivities(upiIntent, PackageManager.MATCH_DEFAULT_ONLY)
            .map { it.activityInfo.packageName }
            .toSet()

        // Step 2: Explicit check — needs each package declared in <queries> or it throws
        val explicitlyFound: Set<String> = knownUpiPackages.values
            .filter { packageName ->
                try {
                    pm.getPackageInfo(packageName, 0)   // 0 is enough; GET_ACTIVITIES not needed
                    true
                } catch (_: PackageManager.NameNotFoundException) {
                    false
                }
            }
            .toSet()

        // Step 3: Merge and map back to friendly names
        val allFound = intentDiscovered + explicitlyFound
        val knownPackageToKey = knownUpiPackages.entries.associate { it.value to it.key }
        return allFound.mapNotNull { packageName ->
            knownPackageToKey[packageName]?.let { alias -> alias to packageName }
        }
    } catch (_: Exception) {
        return emptyList()
    }
}

@Composable
internal actual fun getPlatformContext(): Any? {
    appContext = LocalContext.current
    return  LocalContext.current
}

internal actual fun currentTimeMillis(): Long {
    return System.currentTimeMillis()
}

internal actual fun currentYear(): Int {
    return Calendar.getInstance().get(Calendar.YEAR) % 100
}

internal actual fun currentMonth(): Int {
    return Calendar.getInstance().get(Calendar.MONTH) + 1
}

internal actual fun launchUpiIntent(url: String, onFailure: (Throwable) -> Unit, onSuccess: () -> Unit) {
    try {
        val uri    = url.toUri()
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        // resolveActivity is the safe way to check before startActivity
        val canHandle = appContext.packageManager
            .resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY) != null

        if (canHandle) {
            appContext.startActivity(intent)
            onSuccess()
        } else {
            onFailure(IllegalStateException("No UPI app found to handle intent: $url"))
        }
    } catch (e: Exception) {
        onFailure(e)
    }
}

internal actual class AppLifecycleObserver actual constructor(onStateChange: (AppLifecycleState) -> Unit) {
    private val observer = object : DefaultLifecycleObserver {
        override fun onStart(owner: LifecycleOwner) {
            onStateChange(AppLifecycleState.Foreground)
        }
        override fun onStop(owner: LifecycleOwner) {
            onStateChange(AppLifecycleState.Background)
        }
    }

    actual fun start() {
        ProcessLifecycleOwner.get().lifecycle.addObserver(observer)
    }

    actual fun stop() {
        ProcessLifecycleOwner.get().lifecycle.removeObserver(observer)
    }
}

@Composable
internal actual fun BackHandler(onBack: () -> Unit) {
    BackHandler {
        onBack()
    }
}

internal actual fun isTabletDevice(): Boolean {
    val smallestWidthDp = Resources.getSystem().configuration.smallestScreenWidthDp
    return smallestWidthDp >= 600
}

@OptIn(ExperimentalEncodingApi::class)
internal actual fun base64ToImageBitmap(base64: String): ImageBitmap {
    val cleanBase64 = base64.substringAfter("base64,", base64)

    val bytes = Base64.decode(cleanBase64)

    val bitmap = BitmapFactory.decodeByteArray(
        bytes,
        0,
        bytes.size
    ) ?: error("Unable to decode image")

    return bitmap.asImageBitmap()
}

// androidMain
@Composable
internal actual fun rememberExpressCheckoutPaymentHandler(isTestEnv : Boolean): ExpressCheckoutPaymentHandler {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

    val client =  Wallet.getPaymentsClient(
        context,
        Wallet.WalletOptions.Builder()
            .setEnvironment(if(isTestEnv) WalletConstants.ENVIRONMENT_TEST else WalletConstants.ENVIRONMENT_PRODUCTION)
            .build()
    )

    var pendingCallback by remember { mutableStateOf<((ExpressCheckoutPaymentResult) -> Unit)?>(null) }

    // safe here — rememberLauncherForActivityResult registers during initial
    // composition, before the activity can reach STARTED, unlike calling
    // activity.registerForActivityResult() manually from a class constructor
    val launcher = rememberLauncherForActivityResult(
        TaskResultContracts.GetPaymentDataResult()
    ) { taskResult ->
        val callback = pendingCallback
        when (taskResult.status.statusCode) {
            CommonStatusCodes.SUCCESS -> {
                if(taskResult.result != null) {
                    val json = taskResult.result!!.toJson()
                    val paymentData = Json.decodeFromString<GooglePayExpressCheckoutResponse>(json)
                    val token = paymentData.paymentMethodData.tokenizationData.token
                    callback?.invoke(ExpressCheckoutPaymentResult.Success(token))
                } else {
                    callback?.invoke(ExpressCheckoutPaymentResult.Success())
                }
            }
            CommonStatusCodes.CANCELED -> {
                callback?.invoke(ExpressCheckoutPaymentResult.Cancelled)
            }
            CommonStatusCodes.DEVELOPER_ERROR -> {
                callback?.invoke(ExpressCheckoutPaymentResult.Failure(taskResult?.result?.toString() ?: ""))
            }
            CommonStatusCodes.INTERNAL_ERROR -> {
                callback?.invoke(ExpressCheckoutPaymentResult.Failure(taskResult?.result?.toString() ?: ""))
            }
            else -> {
                callback?.invoke(ExpressCheckoutPaymentResult.Failure(taskResult?.result?.toString() ?: ""))
            }
        }
    }

    return remember(client, launcher, activity) {
        AndroidPaymentHandler(
            activity = activity,
            client = client,
            launcher = launcher,
            onLaunch = {
                pendingCallback = it
            }
        )
    }
}

private fun Context.findActivity(): ComponentActivity {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is ComponentActivity) return ctx
        ctx = ctx.baseContext
    }
    throw IllegalStateException("ExpressCheckout requires a ComponentActivity host")
}

// androidMain — Google Pay via Wallet's PaymentsClient, Revolut Pay via
// RevolutPaySdk (registered explicitly by the merchant in their own
// Activity.onCreate -- see RevolutPaySdk.kt -- NOT created here)
internal class AndroidPaymentHandler(
    private val activity: ComponentActivity,
    private val client: PaymentsClient,
    private val launcher: ActivityResultLauncher<Task<PaymentData>>,
    private val onLaunch: ((ExpressCheckoutPaymentResult) -> Unit) -> Unit
) : ExpressCheckoutPaymentHandler {

    override suspend fun isGooglePayAvailable(config: GooglePayExpressCheckoutConfig,): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            return false
        }

        return try {
            val request = IsReadyToPayRequest.fromJson(
                buildGooglePayConfigJson(config)
            )

            client.isReadyToPay(request).await()
        } catch (_: Exception) {
            false
        }
    }

    override fun isApplePayAvailable(): Boolean = false

    // false if the merchant forgot to call RevolutPaySdk.register(this) in
    // their Activity.onCreate -- hides the button rather than showing one
    // that fails when tapped.
    override fun isRevolutPayAvailable(): Boolean =  RevolutPaySupport.isAvailable() && RevolutPaySDK.isAvailable(activity)

        // false if the merchant forgot to call AffirmSDK.register(this) in
        // their Activity.onCreate -- hides the button rather than showing one
        // that fails when tapped.
        override fun isAffirmAvailable(): Boolean = AffirmSDK.isAvailable(activity)
    

    override fun launchGooglePay(
        request: ExpressCheckoutPaymentRequest,
        config: GooglePayExpressCheckoutConfig,
        onResult: (ExpressCheckoutPaymentResult) -> Unit
    ) {
        onLaunch(onResult)

        val paymentRequest = PaymentDataRequest.fromJson(
            buildGooglePayRequestJson(request, config)
        )

        client.loadPaymentData(paymentRequest)
            .addOnCompleteListener(launcher::launch)
    }

    override fun launchAffirm(
        request: ExpressCheckoutPaymentRequest,
        config: AffirmExpressCheckoutConfig,
        isSandbox: Boolean,
        onResult: (ExpressCheckoutPaymentResult) -> Unit
    ) {
        AffirmSDK.configure(
            publicKey = config.publicKey,
            merchantName = config.merchantName,
            isSandbox = isSandbox
        )

        AffirmSDK.pay(
            activity = activity,
            request = request,
            config = config
        ) { result ->
            onResult(result)
        }
    }

    override fun launchApplePay(
        request: ExpressCheckoutPaymentRequest,
        config: ApplePayExpressCheckoutConfig,
        onResult: (ExpressCheckoutPaymentResult) -> Unit
    ) {
        onResult(
            ExpressCheckoutPaymentResult.Failure(
                "Apple Pay is not supported on Android"
            )
        )
    }

    override fun launchRevolutPay(
        request: ExpressCheckoutPaymentRequest,
        config: RevolutPayExpressCheckoutConfig,
        isSandbox : Boolean,
        onResult: (ExpressCheckoutPaymentResult) -> Unit
    ) {
        val orderToken = config.orderToken

        RevolutPaySDK.configure(
            merchantPublicKey = config.merchantPublicKey
        )

        RevolutPaySDK.pay(
            activity = activity,
            orderToken = orderToken,
            returnUrl = config.revolutReturnUrl
        ) { result ->
            onResult(result)
        }
    }
}

private fun buildGooglePayConfigJson(config: GooglePayExpressCheckoutConfig): String {
    val cardPaymentMethod = config.allowedPaymentMethods
        .firstOrNull { it.type.equals("CARD", ignoreCase = true) }
        ?.let { method ->
            JSONObject().apply {
                put("type", "CARD") // normalize to what Google expects, regardless of backend casing
                put("parameters", JSONObject().apply {
                    put("allowedCardNetworks", JSONArray(method.parameters?.allowedCardNetworks))
                    put("allowedAuthMethods", JSONArray(method.parameters?.allowedAuthMethods))
                })
            }
        } ?: throw IllegalStateException(
        "No CARD entry found in allowedPaymentMethods: ${config.allowedPaymentMethods}"
    )

    return JSONObject().apply {
        put("apiVersion", 2)
        put("apiVersionMinor", 0)
        put("allowedPaymentMethods", JSONArray(listOf(cardPaymentMethod)))
    }.toString()
}

private fun formatGooglePayPrice(amount: Double): String = java.math.BigDecimal(amount.toString()).setScale(2, java.math.RoundingMode.HALF_UP).toPlainString()

private fun buildGooglePayRequestJson(request: ExpressCheckoutPaymentRequest, config: GooglePayExpressCheckoutConfig): String {
    val tokenizationSpecification = JSONObject()
        .put("type", "PAYMENT_GATEWAY")
        .put("parameters", JSONObject()
            .put("gateway", config.gateway)
            .put("gatewayMerchantId", config.merchantId)
        )
    val cardPaymentMethod = config.allowedPaymentMethods
        .firstOrNull { it.type.equals("CARD", ignoreCase = true) }
        ?.let { method ->
            JSONObject().apply {
                put("type", "CARD") // normalize to what Google expects, regardless of backend casing
                put("parameters", JSONObject().apply {
                    put("allowedCardNetworks", JSONArray(method.parameters?.allowedCardNetworks))
                    put("allowedAuthMethods", JSONArray(method.parameters?.allowedAuthMethods))
                })
                put("tokenizationSpecification", tokenizationSpecification)
            }
        } ?: throw IllegalStateException(
        "No CARD entry found in allowedPaymentMethods: ${config.allowedPaymentMethods}"
    )

    val transactionInfo = JSONObject()
        .put("totalPrice", formatGooglePayPrice(request.amount))
        .put("totalPriceStatus", "FINAL")
        .put("currencyCode", request.currencyCode)
        .put("countryCode", request.countryCode)

    if (request.lineItems.isNotEmpty()) {
                val displayItems = JSONArray()
                request.lineItems.forEach { item ->
                        displayItems.put(
                                JSONObject()
                                            .put("label", item.label)
                                .put("type", "LINE_ITEM")
                                .put("price", formatGooglePayPrice(item.amount))
                                .put("status", "FINAL")
                       )
                   }
                transactionInfo.put("displayItems", displayItems)
                transactionInfo.put("totalPriceLabel", request.totalLabel)
            }

    val merchantInfo = JSONObject()
        .put("merchantName", config.merchantName)

    return JSONObject().apply {
        put("apiVersion", 2)
        put("apiVersionMinor", 0)
        put("allowedPaymentMethods", JSONArray(listOf(cardPaymentMethod)))
        put("transactionInfo", transactionInfo)
        put("merchantInfo", merchantInfo)
    }.toString()
}

internal actual fun formatAmount(
    amount: Double,
    minDecimals: Int,
    maxDecimals: Int
): String {
    val nf = NumberFormat.getNumberInstance(Locale.getDefault())
    nf.minimumFractionDigits = minDecimals
    nf.maximumFractionDigits = maxDecimals
    return nf.format(amount)
}

// androidMain
internal actual class QrImageSaver(private val context: Context) {
    actual suspend fun saveBase64Image(base64: String, fileName: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                // Strip data URI prefix if present, e.g. "data:image/png;base64,...."
                val cleanBase64 = base64.substringAfter(",", base64)
                val bytes = Base64.decode(cleanBase64, android.util.Base64.DEFAULT)

                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, "$fileName.png")
                    put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    }
                }

                val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI
                } else {
                    // Pre-Q fallback: write directly to the public Downloads dir
                    @Suppress("DEPRECATION")
                    val downloadsDir =
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                    val file = File(downloadsDir, "$fileName.png")
                    FileOutputStream(file).use { it.write(bytes) }
                    return@runCatching
                }

                val uri = resolver.insert(collection, values)
                    ?: error("Failed to create MediaStore entry")

                resolver.openOutputStream(uri)?.use { it.write(bytes) }
                    ?: error("Failed to open output stream")
            }
        }
}

@Composable
internal actual fun rememberQrImageSaver(): QrImageSaver {
    val context = LocalContext.current
    return remember { QrImageSaver(context) }
}

@Composable
internal actual fun GooglePayButton(
    onClick: () -> Unit,
    modifier: Modifier,
    config : GooglePayExpressCheckoutConfig
) {
    val allowedPaymentMethodsJson = remember(config.allowedPaymentMethods) {
        Json.encodeToString(
            ListSerializer(AllowedPaymentMethods.serializer()),
            config.allowedPaymentMethods
        )
    }

    PayButton(
        onClick = onClick,
        allowedPaymentMethods = allowedPaymentMethodsJson,
        radius = 8.dp,
        modifier = modifier.height(50.dp),
        type = ButtonType.Plain,
        theme = ButtonTheme.Light
    )
}

internal actual object LocalAppLocale {
    private val Default = Locale.getDefault().toString()
    private val LocalCompositionLocale = staticCompositionLocalOf { Default }

    actual val current: String
        @Composable get() = LocalCompositionLocale.current

    @RequiresApi(Build.VERSION_CODES.N)
    @Composable
    actual infix fun provides(value: String?): ProvidedValue<*> {
        val newLocale = value ?: Default
        val config = LocalConfiguration.current
        config.setLocale(Locale(newLocale))
        LocaleList.setDefault(LocaleList(Locale(newLocale)))
        Locale.setDefault(Locale(newLocale))
        return LocalCompositionLocale.provides(newLocale)
    }
}

internal actual fun generateSecureRandomBytes(length: Int): ByteArray {
    val bytes = ByteArray(length)
    SecureRandom().nextBytes(bytes)
    return bytes
}

internal actual suspend fun encryptCardData(
    encryptionKey: String,
    algo: String,
    keyId: String,
    fingerprint: String,
    cardDetails: CardEncryption
): String {
    // Exactly mirrors web's JSON.stringify(cardDetails)
    val cardJson = """{"number":"${cardDetails.number.replace(" ", "")}","expiry_month":"${cardDetails.expiryMonth}","expiry_year":"${cardDetails.expiryYear}","holder_name":"${cardDetails.holderName}","cvv":"${cardDetails.cvv}"}"""


    val keyBytes = android.util.Base64.decode(
        encryptionKey.replace("\\s".toRegex(), ""),
        android.util.Base64.DEFAULT
    )
    val rsaPublicKey = java.security.KeyFactory
        .getInstance("RSA")
        .generatePublic(java.security.spec.X509EncodedKeySpec(keyBytes))
            as java.security.interfaces.RSAPublicKey

    val rsaKey = RSAKey.Builder(rsaPublicKey).build()

    val header = JWEHeader.Builder(
        JWEAlgorithm.RSA_OAEP_256,   // hardcoded — matches web's SHA-256
        EncryptionMethod.A128GCM      // hardcoded — matches web's enc
    )
        .keyID(keyId)
        .x509CertSHA256Thumbprint(Base64URL(fingerprint))
        .build()

    val payload = Payload(cardJson)
    val jweObject = JWEObject(header, payload)
    jweObject.encrypt(RSAEncrypter(rsaKey))
    val jwe = jweObject.serialize()

    return jwe
}