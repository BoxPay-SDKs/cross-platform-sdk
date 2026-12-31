package com.crossplatform.sdk.presentation

import androidx.compose.ui.graphics.Color
import com.crossplatform.sdk.domain.model.SelectedPaymentMethod
import com.crossplatform.sdk.BuildKonfig
import com.crossplatform.sdk.data.handler.CheckoutDetailsHandler
import com.crossplatform.sdk.data.handler.UserDataHandler
import com.crossplatform.sdk.data.model.DeliveryAddress
import com.crossplatform.sdk.data.model.requestBody.CustomFieldsRequest
import com.crossplatform.sdk.data.model.requestBody.ShopperRequest
import com.crossplatform.sdk.domain.handler.AffirmAddress
import com.crossplatform.sdk.domain.handler.ExpressCheckoutLineItem
import com.crossplatform.sdk.domain.model.CountryDetailsModel
import com.crossplatform.sdk.domain.model.SurchargeModel
import com.crossplatform.sdk.domain.model.TransactionStatusEnum
import crossplatformsdk.cross_platform_sdk.generated.resources.Res
import kotlinx.serialization.json.Json
import org.jetbrains.compose.resources.ExperimentalResourceApi

internal fun getEndpoint(isTestEnv: Boolean) : String {
    val baseUrl = if (isTestEnv) BuildKonfig.TEST_API_URL else BuildKonfig.PROD_API_URL
    return "${baseUrl}${BuildKonfig.ROUTE}"
}

internal fun generateRandomAlphanumericString(length: Int): String {
    val charPool = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
    val randomBytes = generateSecureRandomBytes(length)
    return randomBytes
        .map { byte -> charPool[(byte.toInt() and 0xFF) % charPool.length] }
        .joinToString("")
}

internal fun getShopperDetails(): ShopperRequest {
    val userData = UserDataHandler.userData

    val deliveryAddress = DeliveryAddress(
        address1 = userData.address1,
        address2 = userData.address2,
        city = userData.city,
        state = userData.state,
        countryCode = userData.countryCode,
        postalCode = userData.pincode,
        labelType = userData.labelType,
        labelName = userData.labelName
    )

    val customFields = userData.customFields
        .filter { !it.fieldValue.isNullOrBlank() }
        .map {
            CustomFieldsRequest(
                fieldName = it.fieldName.orEmpty(),
                fieldValue = it.fieldValue.orEmpty()
            )
        }

    return ShopperRequest(
        email = userData.email,
        firstName = userData.firstName,
        lastName = userData.lastName,
        phoneNumber = userData.completePhoneNumber,
        uniqueReference = userData.uniqueId,
        dateOfBirth = userData.dob,
        panNumber = userData.pan,
        cpfNumber = userData.cpfNumber,
        deliveryAddress = if (isDeliveryAddressEmpty(deliveryAddress)) null else deliveryAddress,
        customFields = customFields
    )
}

private fun isDeliveryAddressEmpty(address: DeliveryAddress): Boolean {
    return listOf(
        address.address1,
        address.address2,
        address.city,
        address.state,
        address.postalCode
    ).all { it.isNullOrEmpty() }
}

internal fun getAffirmAddress(): AffirmAddress {
    val userData = UserDataHandler.userData

    val fullName = listOfNotNull(
        userData.firstName?.takeIf { it.isNotBlank() },
        userData.lastName?.takeIf { it.isNotBlank() }
    ).joinToString(" ")

    val address1 = userData.address1
    val city = userData.city
    val state = userData.state
    val postalCode = userData.pincode

    return AffirmAddress(
        fullName = fullName,
        street1 = address1 ?: "",
        street2 = userData.address2,
        city = city ?: "",
        regionCode = state ?: "",
        postalCode = postalCode ?: "",
        country = userData.countryCode ?: "USA"
    )
}

internal fun String.toComposeColor(): Color {
    val hex = this.trimStart('#')
    return when (hex.length) {
        6 -> Color(
            red   = hex.take(2).toInt(16) / 255f,
            green = hex.substring(2, 4).toInt(16) / 255f,
            blue  = hex.substring(4, 6).toInt(16) / 255f
        )
        8 -> Color(
            alpha = hex.take(2).toInt(16) / 255f,
            red   = hex.substring(2, 4).toInt(16) / 255f,
            green = hex.substring(4, 6).toInt(16) / 255f,
            blue  = hex.substring(6, 8).toInt(16) / 255f
        )
        else -> Color.Black
    }
}

@OptIn(ExperimentalResourceApi::class)
internal suspend fun loadCountryData(): Map<String, CountryDetailsModel> {
    val bytes = Res.readBytes("files/countryCodes.json")
    val jsonString = bytes.decodeToString()
    return Json.decodeFromString(jsonString)
}

internal fun parseIso8601ToMillis(timestamp: String): Long {
    // "2026-05-07T07:13:41.225323198Z"
    return try {
        val parts     = timestamp.removeSuffix("Z").split("T")
        val dateParts = parts[0].split("-")
        val timeParts = parts[1].split(".")[0].split(":")

        val year   = dateParts[0].toInt()
        val month  = dateParts[1].toInt()
        val day    = dateParts[2].toInt()
        val hour   = timeParts[0].toInt()
        val minute = timeParts[1].toInt()
        val second = timeParts[2].toInt()

        val y = if (month <= 2) year - 1 else year
        val m = if (month <= 2) month + 12 else month
        val a = y / 100
        val b = 2 - a + a / 4
        val jd = (365.25 * (y + 4716)).toLong() +
                (30.6001 * (m + 1)).toLong() +
                day + b - 1524

        val epochDays = jd - 2440588L
        ((epochDays * 86400) + (hour * 3600) + (minute * 60) + second) * 1000L
    } catch (_: Exception) {
        0L
    }
}

internal fun formatTimer(seconds: Long): String {
    val totalSeconds = seconds.coerceAtLeast(0)

    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val secs = totalSeconds % 60

    return when {
        hours > 0 ->
            "${hours.toTwoDigits()}:${minutes.toTwoDigits()}:${secs.toTwoDigits()}"

        else ->
            "${minutes.toTwoDigits()}:${secs.toTwoDigits()}"
    }
}

internal fun formatTransactionTimestamp(
    transactionTimestampLocale: String
): Pair<String, String>? {

    if (transactionTimestampLocale.isBlank()) return null

    try {
        val cleaned = transactionTimestampLocale
            .replace(" IST", "")
            .trim()

        val parts = cleaned.split(" ")
        if (parts.size < 2) return null

        val datePart = parts[0]
        val timePart = parts[1]

        // -------- DATE --------
        val dateComponents = datePart.split("/")
        if (dateComponents.size != 3) return null

        val day = dateComponents[0]
        val month = dateComponents[1]
        val year = dateComponents[2]

        val monthName = when (month) {
            "01" -> "Jan"
            "02" -> "Feb"
            "03" -> "Mar"
            "04" -> "Apr"
            "05" -> "May"
            "06" -> "Jun"
            "07" -> "Jul"
            "08" -> "Aug"
            "09" -> "Sep"
            "10" -> "Oct"
            "11" -> "Nov"
            "12" -> "Dec"
            else -> month
        }

        val formattedDate = "$monthName $day, $year"

        // -------- TIME --------
        val timeComponents = timePart.split(":")
        if (timeComponents.size < 2) return null

        var hour = timeComponents[0].toInt()
        val minute = timeComponents[1]

        val amPm = if (hour >= 12) "PM" else "AM"

        hour = when {
            hour == 0 -> 12
            hour > 12 -> hour - 12
            else -> hour
        }

        val hourStr = if (hour < 10) "0$hour" else hour.toString()

        val formattedTime = "$hourStr:$minute $amPm"

        return Pair(formattedDate, formattedTime)

    } catch (_: Exception) {
        return null
    }
}

private fun Long.toTwoDigits(): String {
    return if (this < 10) "0$this" else this.toString()
}

internal fun resolveErrorMessage(
    reasonCode: String?,
    reason: String?,
    fallback: String
): String {
    return if (reasonCode?.startsWith("UF") == true) {
        reason?.let {
            if (it.contains(':')) it.split(':').getOrNull(1)?.trim() ?: fallback
            else it
        } ?: fallback
    } else {
        fallback
    }
}

internal fun getStatus(status : String) : TransactionStatusEnum {
    return when (status.uppercase()) {
        in listOf("APPROVED", "SUCCESS", "PAID") -> TransactionStatusEnum.SUCCESS
        in listOf("POSTED", "PROCESSING")         -> TransactionStatusEnum.PROCESSING
        "EXPIRED"                                 -> TransactionStatusEnum.EXPIRED
        in listOf("FAILED", "REJECTED")           -> TransactionStatusEnum.FAILED
        "REQUIRESACTION"                          -> TransactionStatusEnum.REQUIRESACTION
        else                                      -> TransactionStatusEnum.NOACTION
    }
}

internal fun getFetchStatus(status : String) : TransactionStatusEnum {
    return when (status.uppercase()) {
        in listOf("APPROVED", "SUCCESS", "PAID") -> TransactionStatusEnum.SUCCESS
        in listOf("POSTED", "PROCESSING")         -> TransactionStatusEnum.PROCESSING
        "EXPIRED"                                 -> TransactionStatusEnum.EXPIRED
        in listOf("FAILED", "REJECTED")           -> TransactionStatusEnum.FAILED
        "REQUIRESACTION"                          -> TransactionStatusEnum.REQUIRESACTION
        else                                      -> TransactionStatusEnum.REQUIRESACTION
    }
}

internal fun buildAddressAndUserDetailsString(): String {
    val checkoutDetails = CheckoutDetailsHandler.checkoutDetails
    val userDetails = UserDataHandler.userData

    val showName = checkoutDetails.isFullNameEnabled
    val showPhone = checkoutDetails.isPhoneEnabled
    val showEmail = checkoutDetails.isEmailEnabled
    val showShipping = checkoutDetails.isShippingAddressEnabled

    val firstName = userDetails.firstName.orEmpty()
    val lastName = userDetails.lastName.orEmpty()
    val phone = userDetails.completePhoneNumber.orEmpty()
    val email = userDetails.email.orEmpty()
    val address1 = userDetails.address1.orEmpty()
    val address2 = userDetails.address2
    val city = userDetails.city.orEmpty()
    val state = userDetails.state.orEmpty()
    val postalCode = userDetails.pincode.orEmpty()

    return buildString {
        // Name / phone line
        when {
            (showPhone && showName) || showShipping -> append("$firstName $lastName ($phone)")
            showName -> append("$firstName $lastName")
            showPhone -> append("($phone)")
        }

        // Email line
        if (showEmail || showShipping) {
            append("\n$email")
        }

        // Address line
        if (showShipping) {
            append("\n")
            append(
                if (!address2.isNullOrEmpty())
                    "$address1, $address2, $city, $state, $postalCode"
                else
                    "$address1, $city, $state, $postalCode"
            )
        }
    }.trim()
}

internal fun buildAddressString(): String {
    val checkoutDetails = CheckoutDetailsHandler.checkoutDetails
    val userDetails = UserDataHandler.userData
    if (!checkoutDetails.isShippingAddressEnabled) return ""

    val address1 = userDetails.address1.orEmpty()
    val address2 = userDetails.address2
    val city = userDetails.city.orEmpty()
    val state = userDetails.state.orEmpty()
    val postalCode = userDetails.pincode.orEmpty()

    return if (!address2.isNullOrEmpty())
        "$address1, $address2, $city, $state, $postalCode"
    else
        "$address1, $city, $state, $postalCode"
}

internal fun List<SelectedPaymentMethod>.withoutBrands(brands: Set<String>): List<SelectedPaymentMethod> =
    filterNot { method -> brands.any { it.equals(method.brand, ignoreCase = true) } }

internal fun surchargeApplicableOn(method: String): Set<String> {
    val m = method.lowercase().trim()
    return when (m) {
        "googlepay", "applepay" -> setOf(m, "wallet")
        "paynow", "paynowqr" -> setOf("paynow", "paynowqr")
        else -> setOf(m)
    }
}

/**
 * The surcharges for PayNow or PIX. Theirs can carry a network and there is only one way to pay
 * each, so the network is not compared. Ones for every method count only without a network.
 */
internal fun qrMethodSurcharges(
    surcharges: List<SurchargeModel>,
    method: String
): List<SurchargeModel> {
    val methods = surchargeApplicableOn(method)
    return surcharges.filter {
        val applicable = it.applicableOn.lowercase().trim()
        if (applicable.isEmpty()) it.network.isBlank() else applicable in methods
    }
}

/** [total] without the surcharges added for paying by [method]. */
internal fun amountWithoutExpressSurcharge(
    total: Double,
    surcharges: List<SurchargeModel>,
    method: String
): Double {
    val methods = surchargeApplicableOn(method)
    return total - surcharges
        .filter { it.applicableOn.lowercase().trim() in methods }
        .sumOf { it.amount }
}

/**
 * Whether the total may be worked out again. Not while a payment is loading or the Swipe to Pay
 * sheet owns it, and never once paid: the success screen and receipt show what was charged.
 */
internal fun canRecalculateAmount(
    isLoading: Boolean,
    isSwipeSheetOpen: Boolean,
    isPaid: Boolean
): Boolean = !isLoading && !isSwipeSheetOpen && !isPaid

/**
 * The surcharges listed on their own for express checkout: the ones for every method
 * (no "applicableOn") and the ones for [method].
 */
internal fun expressSurcharges(
    surcharges: List<SurchargeModel>,
    method: String
): List<SurchargeModel> {
    val methods = surchargeApplicableOn(method)
    return surcharges.filter {
        val applicable = it.applicableOn.lowercase().trim()
        (applicable.isEmpty() || applicable in methods) && it.network.isBlank()
    }
}

internal fun buildGooglePayLineItems(
    surcharges: List<SurchargeModel>,
    totalAmount: Double,
    subTotalLabel: String,
    method: String = "googlepay"
): List<ExpressCheckoutLineItem> {
    val applied = expressSurcharges(surcharges, method)
    if (applied.isEmpty()) return emptyList()
    val subTotal = totalAmount - applied.sumOf { it.amount }
    return listOf(ExpressCheckoutLineItem(label = subTotalLabel, amount = subTotal, isSubtotal = true)) +
        applied.map { ExpressCheckoutLineItem(label = it.title, amount = it.amount) }
}

internal fun isPresentInSurchargeModel(surchargeModel: List<SurchargeModel>, selectedMethod : String) : Boolean {
    val methods = surchargeApplicableOn(selectedMethod)
    return surchargeModel.any { it.applicableOn.lowercase().trim() in methods }
}

/**
 * The surcharges that apply to paying by [method] / [network]. This is the only filter: the amount
 * shown and the codes sent with the request both come from it, so they cannot drift apart.
 * Entries without an "applicableOn" apply to every method, the rest only to their own.
 */
internal fun surchargesFor(
    surcharges: List<SurchargeModel>,
    method: String,
    network: String,
    isTablet: Boolean
): List<SurchargeModel> {
    val methods = surchargeApplicableOn(method)
    return surcharges.filter { item ->
        val applicable = item.applicableOn.lowercase().trim()
        val methodMatches = applicable.isEmpty() || applicable in methods
        val networkMatches = item.network.isBlank() ||
                item.network.replace(" ", "").equals(network.replace(" ", ""), true)
        // A saved card has no known classification (credit/debit), so skip those entries
        val classificationMatches = applicable != "card" || item.classification.isBlank()
        // QR is only offered on tablets
        val isQrOnly = item.network.equals("UpiQr", true) || item.network.equals("UpiQrOtm", true)
        methodMatches && networkMatches && classificationMatches && (isTablet || !isQrOnly)
    }
}

internal fun payableAmount(
    amountWithoutSurcharge: Double,
    surcharges: List<SurchargeModel>,
    method: String,
    network: String,
    isTablet: Boolean
): Double = amountWithoutSurcharge + surchargesFor(surcharges, method, network, isTablet).sumOf { it.amount }

/** Extra charged for paying this way, shown under the option. Null when there is none. */
internal fun methodSurchargeFee(
    surcharges: List<SurchargeModel>,
    method: String,
    network: String,
    isTablet: Boolean
): Double? = surchargesFor(surcharges, method, network, isTablet)
    .filter { it.applicableOn.isNotBlank() }
    .sumOf { it.amount }
    .takeIf { it > 0.0 }

internal fun formatPercent(percent : Double) : String {
    return  if (percent % 1.0 == 0.0) {
        percent.toInt().toString()
    } else {
        percent.toString()
    }
}

internal fun String.stripHtmlTags(): String {
    return this
        .replace(Regex("<[^>]*>"), " ")
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace(Regex("\\s+"), " ")
        .trim()
}

private val htmlComment = Regex("<!--[\\s\\S]*?-->")
private val autoSubmitForm = Regex(
    """<form\b[^>]*\sid\s*=\s*(["']?)autosubmit-form\1(?=[\s/>])""",
    RegexOption.IGNORE_CASE
)
private val ownScript = Regex("""<script\b|\sonload\s*=""", RegexOption.IGNORE_CASE)

/**
 * Some 3DS responses hold only a form with id `autosubmit-form` and nothing to post it,
 * which renders as a blank page. Adds the missing submit script.
 * HTML that has any script or onload of its own is left alone, so a form is never posted twice.
 */
internal fun withAutoSubmit(html: String): String {
    val markup = html.replace(htmlComment, "")
    if (!autoSubmitForm.containsMatchIn(markup) || ownScript.containsMatchIn(markup)) return html
    return html + "<script>var f=document.getElementById('autosubmit-form');" +
        "if(f && !window.__bpSubmitted){window.__bpSubmitted=true; f.submit();}</script>"
}
