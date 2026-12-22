package com.crossplatform.sdk.presentation.viewmodel

import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.crossplatform.sdk.data.ApiResponse
import com.crossplatform.sdk.data.handler.CheckoutDetailsHandler
import com.crossplatform.sdk.data.handler.UserDataHandler
import com.crossplatform.sdk.data.model.AnalyticsEvents
import com.crossplatform.sdk.data.model.FetchCardDetails
import com.crossplatform.sdk.domain.model.CardEncryption
import com.crossplatform.sdk.domain.model.SurchargeModel
import com.crossplatform.sdk.domain.repo.CallUIAnalyticsRepo
import com.crossplatform.sdk.domain.repo.CardScreenRepo
import com.crossplatform.sdk.domain.repo.FetchStatusRepo
import com.crossplatform.sdk.presentation.UiState
import com.crossplatform.sdk.presentation.currentMonth
import com.crossplatform.sdk.presentation.currentYear
import com.crossplatform.sdk.presentation.sharedContext.fetchStatusWithAutoRefund
import com.crossplatform.sdk.presentation.sharedContext.handlePaymentResponse
import com.crossplatform.sdk.presentation.sharedContext.handleUpiCollectFetchStatus
import crossplatformsdk.cross_platform_sdk.generated.resources.Res
import crossplatformsdk.cross_platform_sdk.generated.resources.ic_amex
import crossplatformsdk.cross_platform_sdk.generated.resources.ic_card
import crossplatformsdk.cross_platform_sdk.generated.resources.ic_diners
import crossplatformsdk.cross_platform_sdk.generated.resources.ic_maestro
import crossplatformsdk.cross_platform_sdk.generated.resources.ic_masterCard
import crossplatformsdk.cross_platform_sdk.generated.resources.ic_rupay
import crossplatformsdk.cross_platform_sdk.generated.resources.ic_union_pay
import crossplatformsdk.cross_platform_sdk.generated.resources.ic_visa
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

internal class CardScreenViewModel(
    private val repo : CardScreenRepo,
    private val fetchStatusRepo : FetchStatusRepo,
    private val analyticsRepo : CallUIAnalyticsRepo
) : ViewModel() {

    val isBoxPayAnimationVisible = MutableStateFlow(false)
    val showWebview = MutableStateFlow(false)
    val url = mutableStateOf<String?>(null)
    val htmlString = mutableStateOf<String?>(null)

    private val _cardDetails = MutableStateFlow<UiState<FetchCardDetails>>(UiState.Loading)

    // --- Field States ---
    var cardNumberText     =  mutableStateOf("")
    var cardHolderNameText =  mutableStateOf("")
    var cardExpiryText     =  mutableStateOf("")
    var cardCvvText        =  mutableStateOf("")
    var cardNickNameText   =  mutableStateOf("")

    // --- Validation States ---
    var cardNumberError       = mutableStateOf(false)
    var cardHolderNameError   =  mutableStateOf(false)
    var cardExpiryError       = mutableStateOf(false)
    var cardCvvError          =  mutableStateOf(false)

    var cardNumberErrorText     = mutableStateOf("Required")
    var cardHolderNameErrorText = mutableStateOf("Required")
    var cardExpiryErrorText     = mutableStateOf("Required")
    var cardCvvErrorText        = mutableStateOf("Required")

    var cardNumberValid  =  mutableStateOf(true)
    var cardExpiryValid  =  mutableStateOf(true)
    var methodEnabled    =  mutableStateOf(true)
    var cardValid        =  mutableStateOf(false)

    var maxCvvLength        = mutableStateOf(3)
    var maxCardNumberLength =  mutableStateOf(19)
    var minCardNumberLength = mutableStateOf(16)
    var cardSelectedIcon    = mutableStateOf(Res.drawable.ic_card)
    var cardSelectedNetwork = mutableStateOf("")
    val cardSelectedSpecification = mutableStateOf("")

    val amountBeforeSurcharge = mutableStateOf(0.0)
    val cardIssuerDetails = mutableStateOf("")
    val cardLast4 = mutableStateOf("")

    var isSavedCardCheckBoxClicked =  mutableStateOf(true)
    var showCvvInfo                =  mutableStateOf(false)
    var showKnowMoreDialog         =  mutableStateOf(false)

    val showNativeOtpBottomSheet = mutableStateOf(false)
    val isNativeOtpInvalid = mutableStateOf(false)
    val minOtpLength = mutableStateOf(0)
    val maxOtpLength = mutableStateOf(0)
    val isNativeOtpLoading = mutableStateOf(false)

    val showExpiredNativeOtpBottomSheet = mutableStateOf(false)

    private var fetchStatusJob: Job? = null
    private var lastFetchedBin: String? = null

    val appliedSurcharge = mutableStateOf<List<SurchargeModel>>(emptyList())

    init {
        val firstName = UserDataHandler.firstNameFlow.value.orEmpty().trim()
        val lastName  = UserDataHandler.lastNameFlow.value?.trim().orEmpty()
        cardHolderNameText.value = if (lastName.isNotEmpty()) "$firstName $lastName" else firstName
    }

    override fun onCleared() {
        super.onCleared()
        fetchStatusJob?.cancel()
    }

    fun fetchCardDetails(cardNumber : String, isTestEnv: Boolean) {
        viewModelScope.launch {
            val response = repo.getCardDetails(cardNumber)
            // Ignore a reply for a card that is no longer in the field.
            if (cardNumber != lastFetchedBin) return@launch
            when(response) {
                is ApiResponse.Success -> {
                    val data = response.data
                    methodEnabled.value = data.methodEnabled
                    updateCardIcon(isTestEnv, data.paymentMethod.brand, data.paymentMethod.classification ?: "")
                    _cardDetails.value = UiState.Success(data)
                }
                is ApiResponse.Error -> {
                    callUiAnalytics(
                        AnalyticsEvents.PAYMENT_CATEGORY_SELECTED.value,
                        message = "BIN failure ${response.errorBody}",
                        screenName = "CardScreenViewModel;l"
                    )
                }
                else -> {
                    // no instructions to be performed
                    cardSelectedIcon.value = Res.drawable.ic_card
                    maxCvvLength.value = 3
                    maxCardNumberLength.value = 16
                    minCardNumberLength.value = 16
                }
            }

        }
    }

    // --- Luhn Validation ---
    fun isValidCardNumberByLuhn(number: String): Boolean {
        if (number.length < 13) return false
        var sum          = 0
        var isSecondDigit = false
        for (i in number.indices.reversed()) {
            var d = number[i].digitToInt()
            if (isSecondDigit) d *= 2
            sum          += d / 10
            sum          += d % 10
            isSecondDigit = !isSecondDigit
        }
        return sum % 10 == 0
    }

    // --- Card Validity Check ---
    fun checkCardValid(isTestEnv : Boolean) {
        val baseValid =
            !cardNumberError.value && !cardExpiryError.value && !cardCvvError.value && !cardHolderNameError.value &&
                    (cardNumberText.value.replace(" ", "").length in minCardNumberLength.value..maxCardNumberLength.value || isTestEnv) &&
                    !cardNumberText.value.startsWith('0') &&
                    cardExpiryText.value.length == 4 &&
                    cardCvvText.value.length == maxCvvLength.value &&
                    cardHolderNameText.value.isNotEmpty()
        cardValid.value = baseValid
    }

    // --- Handle Card Number Change ---
    fun handleCardNumberChange(text: String, isTestEnv: Boolean) {
        // ← only store raw digits, no formatting
        val digits = text.filter { it.isDigit() }

        // A different card replaced the old one: drop its limits before cutting the length.
        val previousBin = lastFetchedBin
        if (previousBin != null && !digits.startsWith(previousBin)) {
            resetCardNumberRules()
        }

        val cleaned = digits.take(maxCardNumberLength.value)
        cardNumberText.value = cleaned

        if (cleaned.isEmpty()) {
            clearSurcharge()
            resetCardNumberRules()
            cardSelectedIcon.value = Res.drawable.ic_card
            maxCvvLength.value     = 3
            lastFetchedBin         = null
            checkCardValid(isTestEnv)
            return
        }

        validateCardNumber()

        if (cleaned.length >= 9 && !cleaned.startsWith("0")) {
            val bin = cleaned.take(9)
            if (bin != lastFetchedBin) {
                clearSurcharge()
                methodEnabled.value = true
                lastFetchedBin = bin
                fetchCardDetails(cardNumber = bin, isTestEnv)
            }
        } else {
            clearSurcharge()
            lastFetchedBin = null
        }

        if (cleaned.length < 9) {
            cardSelectedIcon.value = Res.drawable.ic_card
            maxCvvLength.value     = 3
            resetCardNumberRules()
        }
        refreshCardNumberState()
    }

    // Keeps the field error and the Pay button in step with the number and its rules.
    private fun refreshCardNumberState() {
        val number = cardNumberText.value
        cardNumberError.value = number.isEmpty() || number.startsWith("0") ||
                (/*!isTestEnv &&*/ (!methodEnabled.value || !cardNumberValid.value))
    }

    private fun resetCardNumberRules() {
        maxCardNumberLength.value = 19
        minCardNumberLength.value = 16
        cardNumberValid.value     = true
        methodEnabled.value       = true
    }

    // Luhn check for any length the current card allows.
    private fun validateCardNumber() {
        val number = cardNumberText.value
        if (number.length == maxCardNumberLength.value) {
            cardNumberValid.value = isValidCardNumberByLuhn(number)
        }
    }

    private fun clearSurcharge() {
        if (appliedSurcharge.value.isNotEmpty()) {
            CheckoutDetailsHandler.setAmount(amountBeforeSurcharge.value)
            appliedSurcharge.value = emptyList()
        }
    }

    // --- Update icon from API ---
    fun updateCardIcon(isTestEnv: Boolean, brand : String, classification : String) {
        cardSelectedNetwork.value = brand
        cardSelectedSpecification.value = classification
        if(appliedSurcharge.value.isEmpty()) {
            amountBeforeSurcharge.value = CheckoutDetailsHandler.amountFlow.value
            val surchargeList = CheckoutDetailsHandler.surchargeDetailsFlow.value
            appliedSurcharge.value = surchargeList.filter { item ->
                val applicable = item.applicableOn.lowercase().trim()

                val methodMatches = applicable.isNotEmpty() &&
                        applicable == "card"

                val networkMatches = item.network.isBlank() ||
                        item.network.replace(" ", "").equals(brand.replace(" ", ""), true)

                val classificationMatches = item.classification.isBlank() ||
                        item.classification.replace(" ", "").equals(classification.replace(" ", ""), true)

                methodMatches && networkMatches && classificationMatches
            }
            val amountAfterSurcharge = appliedSurcharge.value.sumOf { it.amount } + amountBeforeSurcharge.value

            CheckoutDetailsHandler.setAmount(amountAfterSurcharge)
        }
        when (brand) {
            "VISA"            -> { cardSelectedIcon.value = Res.drawable.ic_visa;       maxCvvLength.value = 3; maxCardNumberLength.value = 16; minCardNumberLength.value = 16 }
            "Mastercard"      -> { cardSelectedIcon.value = Res.drawable.ic_masterCard; maxCvvLength.value = 3; maxCardNumberLength.value = 16; minCardNumberLength.value = 16 }
            "RUPAY"           -> { cardSelectedIcon.value = Res.drawable.ic_rupay;      maxCvvLength.value = 3; maxCardNumberLength.value = 16; minCardNumberLength.value = 16 }
            "AmericanExpress" -> { cardSelectedIcon.value = Res.drawable.ic_amex;       maxCvvLength.value = 4; maxCardNumberLength.value = if (isTestEnv) 16 else 15; minCardNumberLength.value = if(isTestEnv) 16 else 15}
            "Maestro"         -> { cardSelectedIcon.value = Res.drawable.ic_maestro;    maxCvvLength.value = 3; maxCardNumberLength.value = 19; minCardNumberLength.value = 12 }
            "Diners"         -> { cardSelectedIcon.value = Res.drawable.ic_diners;    maxCvvLength.value = 3; maxCardNumberLength.value = 16; minCardNumberLength.value = 16 }
            "ChinaUnionPay"  -> { cardSelectedIcon.value = Res.drawable.ic_union_pay;  maxCvvLength.value = 3; maxCardNumberLength.value = 19; minCardNumberLength.value = 16 }
            else              -> { cardSelectedIcon.value = Res.drawable.ic_card;       maxCvvLength.value = 3; maxCardNumberLength.value = 16; minCardNumberLength.value = 16 }
        }
    }

    // --- Handle Expiry Change ---
    fun handleExpiryChange(text: String, isTestEnv: Boolean) {
        // ← only store raw digits, no slash
        val cleaned = text.filter { it.isDigit() }.take(4)

        // Auto prefix 0 for month > 1
        val adjusted = if (cleaned.length == 1 && cleaned.toInt() > 1) "0$cleaned"
        else cleaned

        cardExpiryText.value = adjusted   // ← store "MMYY" not "MM/YY"

        var monthError = false
        var yearError  = false

        if (adjusted.length >= 2) {
            val month = adjusted.take(2).toInt()
            monthError = month !in 1..12
        }
        if (adjusted.length == 4) {
            val curYear   = currentYear()
            val curMonth  = currentMonth()
            val enteredMonth = adjusted.take(2).toInt()
            val enteredYear  = adjusted.drop(2).toInt()
            yearError = enteredYear < curYear ||
                    (enteredYear == curYear && enteredMonth < curMonth)
        }
        cardExpiryValid.value = !monthError && !yearError
        checkCardValid(isTestEnv)
    }

    fun postCardRequest(isSICheckBoxClicked : Boolean, surcharge : List<String>?) {
        viewModelScope.launch {
            callUiAnalytics(
                event = AnalyticsEvents.PAYMENT_CATEGORY_SELECTED.value,
                screenName = "CardScreenViewModel",
                message = "payment category selected"
            )
            callUiAnalytics(
                event = AnalyticsEvents.PAYMENT_INITIATED.value,
                screenName = "CardScreenViewModel",
                message = "payment initiated"
            )
            isBoxPayAnimationVisible.value = true
            val response = repo.postCardDetails(
                type = "card/plain",
                cardNumber = cardNumberText.value,
                cardName = cardHolderNameText.value,
                expiry = formatExpiryForApi(cardExpiryText.value),
                cvv = cardCvvText.value,
                nickName = cardNickNameText.value,
                isSaveInstrumentCheckboxClicked = isSavedCardCheckBoxClicked.value,
                isSICheckboxClicked = !isSICheckBoxClicked,
                surcharges = surcharge
            )
            handlePaymentResponse(
                response = response,
                isCardPayment = true,
                onSetPaymentHtml = {html ->
                    htmlString.value = html
                    setWebViewScreen(true)
                },
                onOpenUpiIntent = {
                    // no operations
                },
                onNavigateToTimer = {
                    // no operations
                },
                onOpenQr = {_,_ ->
                    // no operations
                },
                onSetPaymentUrl = {responseUrl ->
                    url.value = responseUrl
                    setWebViewScreen(true)
                },
                onSetNativeOtp = { min, max, responseUrl, html, issuer, last4 ->
                    minOtpLength.value = min
                    maxOtpLength.value = max
                    cardIssuerDetails.value = issuer
                    cardLast4.value = last4
                    if(html.isBlank()) {
                        url.value = responseUrl
                    } else {
                        htmlString.value = html
                    }
                    showNativeOtpBottomSheet.value = true
                    isBoxPayAnimationVisible.value = false
                },
                setIsBoxPayAnimationVisible = {isBoxPayAnimationVisible.value = it},
                errorMessage = CheckoutDetailsHandler.checkoutDetails.errorMessage,
                cardEncryption = CardEncryption(
                    number = cardNumberText.value,
                    expiryMonth = cardExpiryText.value.take(2),
                    expiryYear = "20${cardExpiryText.value.drop(2)}",
                    holderName = cardHolderNameText.value,
                    cvv = cardCvvText.value
                )
            )
        }
    }

    fun callFetchStatus(inquiryResult : String) {
        viewModelScope.launch {
            CheckoutDetailsHandler.setInquiryToken(inquiryResult)
            isBoxPayAnimationVisible.value = true
            fetchStatusWithAutoRefund(
                fetchStatusRepo = fetchStatusRepo,
                setIsBoxPayAnimationVisible = {isBoxPayAnimationVisible.value = it},
                onAutoRetry = {
                    CheckoutDetailsHandler.showAutoRetryDropDown({ autoRetryInitiatePayment() })
                    isBoxPayAnimationVisible.value = false
                }
            )
        }
    }

    fun autoRetryInitiatePayment() {
        viewModelScope.launch {
            isBoxPayAnimationVisible.value = true
            val checkoutDetails = CheckoutDetailsHandler.checkoutDetails
            val response = fetchStatusRepo.autoRetryInitiatePayment(checkoutDetails.transactionId)
            handlePaymentResponse(
                response = response,
                onSetPaymentUrl = {
                    url.value = it
                    setWebViewScreen(true)
                },
                onSetPaymentHtml = {
                    htmlString.value = it
                    setWebViewScreen(true)
                },
                onNavigateToTimer = {
                    // no operation
                },
                onOpenQr = {_, _ ->
                    // no operation
                },
                onOpenUpiIntent = {_ ->
                    // no operation
                },
                onSetNativeOtp = { min, max, responseUrl, html, issuer, last4 ->
                    minOtpLength.value = min
                    maxOtpLength.value = max
                    cardIssuerDetails.value = issuer
                    cardLast4.value = last4
                    if(html.isBlank()) {
                        url.value = responseUrl
                    } else {
                        htmlString.value = html
                    }
                    showNativeOtpBottomSheet.value = true
                    isBoxPayAnimationVisible.value = false
                },
                errorMessage = CheckoutDetailsHandler.checkoutDetails.errorMessage,
                setIsBoxPayAnimationVisible = {
                    isBoxPayAnimationVisible.value = it
                },
                cardEncryption = CardEncryption(
                    number = cardNumberText.value,
                    expiryMonth = cardExpiryText.value.take(2),
                    expiryYear = "20${cardExpiryText.value.drop(2)}",
                    holderName = cardHolderNameText.value,
                    cvv = cardCvvText.value
                )
            )
        }
    }

    fun formatExpiryForApi(expiry: String): String {
        if (expiry.length != 4) return ""
        val month = expiry.take(2)       // "05"
        val year  = "20${expiry.drop(2)}" // "30" → "2030"
        return "$year-$month"            // "2030-05"
    }

    fun setWebViewScreen(boolean: Boolean) {
        showWebview.value = boolean
        CheckoutDetailsHandler.setIsWebViewVisible(boolean)
    }

    fun callUiAnalytics(
        event : String,
        screenName : String,
        message : String
    ) {
        viewModelScope.launch {
            analyticsRepo.callUiAnalytics(event, screenName, message)
        }
    }

    fun resolveSurchargeList(
        selectedMethod: String,
        selectedNetwork: String = "",
        selectedClassification: String = ""
    ): List<String>? {
        val surcharges = CheckoutDetailsHandler.surchargeDetailsFlow.value
        val filtered = surcharges.filter { item ->
            val applicable = item.applicableOn.lowercase().trim()

            val methodMatches = applicable.isNotEmpty() &&
                    applicable == selectedMethod.lowercase().trim()

            val networkMatches = item.network.isBlank() ||
                    item.network.replace(" ", "").equals(selectedNetwork.replace(" ", ""), true)

            val classificationMatches = item.classification.isBlank() ||
                    item.classification.replace(" ", "").equals(selectedClassification.replace(" ", ""), true)

            (applicable.isBlank() || methodMatches) && networkMatches && classificationMatches
        }
        return filtered.map { it.surchargeCode }.ifEmpty { null }
    }

    fun submitOtp(otp : String,isTestEnv: Boolean) {
        isNativeOtpInvalid.value = false
        isNativeOtpLoading.value = true
        viewModelScope.launch {
            val response = repo.submitOtp(otp, CheckoutDetailsHandler.transactionFlow.value.second, isTestEnv)
            when (response) {
                is ApiResponse.Success -> {
                    val data = response.data
                    if(data.success) {
                        showNativeOtpBottomSheet.value = false
                        isBoxPayAnimationVisible.value = true
                        startFetchStatusPolling("", autoRefundOnPending = true)
                    } else {
                        isNativeOtpInvalid.value = true
                        isNativeOtpLoading.value = false
                    }
                }
                else -> {
                    isNativeOtpLoading.value = false
                }
            }
        }
    }

    fun resendOtp(isTestEnv: Boolean) {
        isNativeOtpLoading.value = true
        isNativeOtpInvalid.value = false
        viewModelScope.launch {
            val response = repo.resendOtp( CheckoutDetailsHandler.transactionFlow.value.second, isTestEnv)
            isNativeOtpLoading.value = false
            when (response) {
                else -> {
                    // no op
                }
            }
        }
    }

    fun startFetchStatusPolling(inquiryResult: String, autoRefundOnPending: Boolean = false) {
        fetchStatusJob?.cancel()
        fetchStatusJob = viewModelScope.launch {
            while (isActive) {
                callUpiCollectFetchStatue(inquiryResult, autoRefundOnPending)
                delay(4000L)
            }
        }
    }
    fun callUpiCollectFetchStatue(inquiryResult : String, autoRefundOnPending : Boolean = false) {
        viewModelScope.launch {
            CheckoutDetailsHandler.setInquiryToken(inquiryResult)
            if (autoRefundOnPending) {
                fetchStatusWithAutoRefund(
                    fetchStatusRepo = fetchStatusRepo,
                    setIsBoxPayAnimationVisible = {
                        stopFetchStatusPolling()
                        isBoxPayAnimationVisible.value = it
                    },
                    onAutoRetry = {},
                    isPollingFlow = true
                )
                return@launch
            }
            val response = fetchStatusRepo.fetchStatus()
            handleUpiCollectFetchStatus(
                response = response,
                setIsBoxPayAnimationVisible = {
                    stopFetchStatusPolling()
                    isBoxPayAnimationVisible.value = it
                }
            )
        }
    }

    fun stopFetchStatusPolling() {
        fetchStatusJob?.cancel()
        fetchStatusJob = null
    }

    fun cancelNativeOtpTransaction() {
        viewModelScope.launch {
            isBoxPayAnimationVisible.value = true
            val checkoutDetails = CheckoutDetailsHandler.checkoutDetails
            val response = repo.cancelNativeOtpTransaction(checkoutDetails.transactionId)
            handlePaymentResponse(
                response = response,
                onSetPaymentUrl = {
                    // no operation
                },
                onSetPaymentHtml = {
                   // no operation
                },
                onNavigateToTimer = {
                    // no operation
                },
                onOpenQr = {_, _ ->
                    // no operation
                },
                onOpenUpiIntent = {_ ->
                    // no operation
                },
                onSetNativeOtp = { _, _, _, _,_,_ ->
                   // no op
                },
                errorMessage = CheckoutDetailsHandler.checkoutDetails.errorMessage,
                setIsBoxPayAnimationVisible = {
                    isBoxPayAnimationVisible.value = it
                }
            )
        }
    }

    fun nativeOtpPageExpired() {
        val checkoutDetails = CheckoutDetailsHandler.checkoutDetails
        showExpiredNativeOtpBottomSheet.value = true // not checking the response because technically this api should pass everytime and as the timer expired so need to initiate the new transaction.
        viewModelScope.launch {
            repo.expireNativeOtpTransaction(checkoutDetails.transactionId)
        }
    }
}