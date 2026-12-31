package com.crossplatform.sdk.presentation.viewmodel

import com.crossplatform.sdk.presentation.components.withDisplayName
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.crossplatform.sdk.data.ApiResponse
import com.crossplatform.sdk.data.handler.CheckoutDetailsHandler
import com.crossplatform.sdk.data.handler.SDKPaymentResponseHandler
import com.crossplatform.sdk.data.handler.UserDataHandler
import com.crossplatform.sdk.data.model.AnalyticsEvents
import com.crossplatform.sdk.data.model.FetchCardDetails
import com.crossplatform.sdk.data.model.SDKPaymentResponse
import com.crossplatform.sdk.domain.mapper.toUiModel
import com.crossplatform.sdk.domain.model.PaymentMethodTab
import com.crossplatform.sdk.domain.model.AppLifecycleState
import com.crossplatform.sdk.domain.model.CPF_LENGTH
import com.crossplatform.sdk.domain.model.formatCpf
import com.crossplatform.sdk.domain.model.isPixInstrument
import com.crossplatform.sdk.presentation.decodeQrCode
import com.crossplatform.sdk.domain.model.CardEncryption
import com.crossplatform.sdk.domain.model.CountryDetailsModel
import com.crossplatform.sdk.domain.model.MainScreenModel
import com.crossplatform.sdk.domain.model.SelectedPaymentMethod
import com.crossplatform.sdk.domain.model.SurchargeModel
import com.crossplatform.sdk.domain.model.TransactionStatusEnum
import com.crossplatform.sdk.domain.repo.CallUIAnalyticsRepo
import com.crossplatform.sdk.domain.repo.CardScreenRepo
import com.crossplatform.sdk.domain.repo.FetchStatusRepo
import com.crossplatform.sdk.domain.repo.MainScreenRepo
import com.crossplatform.sdk.domain.repo.OtherPaymentMethodRepo
import com.crossplatform.sdk.presentation.AppLifecycleObserver
import com.crossplatform.sdk.presentation.UiState
import com.crossplatform.sdk.presentation.components.upiRegex
import com.crossplatform.sdk.presentation.currentMonth
import com.crossplatform.sdk.presentation.currentYear
import com.crossplatform.sdk.presentation.loadCountryData
import com.crossplatform.sdk.presentation.sharedContext.AutoRefundHandler
import com.crossplatform.sdk.presentation.sharedContext.fetchStatusWithAutoRefund
import com.crossplatform.sdk.presentation.sharedContext.handlePaymentResponse
import com.crossplatform.sdk.presentation.sharedContext.handleUpiCollectFetchStatus
import com.crossplatform.sdk.presentation.expressSurchargeCodes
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
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

internal class BoxPayElementsViewModel (
    private val repo: MainScreenRepo,
    private val cardRepo : CardScreenRepo,
    private val analyticsRepo : CallUIAnalyticsRepo,
    private val fetchStatusRepo: FetchStatusRepo,
    private val otherPaymentMethodRepo: OtherPaymentMethodRepo
) : ViewModel() {

    private val _state = MutableStateFlow<UiState<MainScreenModel>>(UiState.Loading)
    val state: StateFlow<UiState<MainScreenModel>> = _state
    private var isSessionLoaded = false

    val isToastVisible = MutableStateFlow(false)
    private var countryData: Map<String, CountryDetailsModel> = emptyMap()
    private var countdownJob: Job? = null
    val isBoxPayAnimationLoading = MutableStateFlow(false)
    val proceedToTimer = mutableStateOf(false)
    val upiId = mutableStateOf("")
    val upiIntentUrl = mutableStateOf("")

    val isUpiOpening = mutableStateOf(false)

    val showWebViewScreen = MutableStateFlow(false)

    private var fetchStatusJob: Job? = null

    val recommendedList = mutableStateOf<List<SelectedPaymentMethod>>(emptyList())
    val upiRecommendedList = mutableStateOf<List<SelectedPaymentMethod>>(emptyList())
    val cardsRecommendedList = mutableStateOf<List<SelectedPaymentMethod>>(emptyList())

    val qrTimer = mutableStateOf(0)
    val qrImage = mutableStateOf("")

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
    val showNativeOtpBottomSheet = mutableStateOf(false)
    val cardIssuerDetails = mutableStateOf("")
    val cardLast4 = mutableStateOf("")
    val isNativeOtpInvalid = mutableStateOf(false)
    val appliedSurcharge = mutableStateOf<List<SurchargeModel>>(emptyList())
    var cardExpiryValid  =  mutableStateOf(true)
    var methodEnabled    =  mutableStateOf(true)
    var cardValid        =  mutableStateOf(false)
    var cardSelectedNetwork = mutableStateOf("")
    val minOtpLength = mutableStateOf(0)
    val maxOtpLength = mutableStateOf(0)
    val isNativeOtpLoading = mutableStateOf(false)
    val cardSelectedSpecification = mutableStateOf("")

    var maxCvvLength        = mutableStateOf(3)
    var maxCardNumberLength =  mutableStateOf(19)
    var minCardNumberLength = mutableStateOf(16)
    val amountBeforeSurcharge = mutableStateOf(0.0)
    var cardSelectedIcon    = mutableStateOf(Res.drawable.ic_card)

    private var lastFetchedBin: String? = null

    var isSavedCardCheckBoxClicked =  mutableStateOf(true)
    var showCvvInfo                =  mutableStateOf(false)
    var showKnowMoreDialog         =  mutableStateOf(false)

    private val allBanks = mutableStateOf<List<SelectedPaymentMethod>>(emptyList())
    val netBankingSearchQuery = mutableStateOf("")

    private val _uiState = MutableStateFlow<UiState<List<SelectedPaymentMethod>>>(UiState.Loading)
    val uiState : StateFlow<UiState<List<SelectedPaymentMethod>>> get() = _uiState
    private fun cardValidFlow(): Flow<Boolean> = snapshotFlow { cardValid.value }
    val showExpiredNativeOtpBottomSheet = mutableStateOf(false)



    private val lifecycleObserver = AppLifecycleObserver { state ->
        if (state == AppLifecycleState.Foreground && isUpiOpening.value) {
            upiIntentUrl.value = ""
            callFetchStatus("")
        }
    }

    val isQRLoaded = mutableStateOf(false)

    // ── PayNow and PIX tabs; the QR itself is qrImage / qrTimer ──
    val cpf = mutableStateOf("")
    val copyCode = mutableStateOf<String?>(null)
    val isQrExpired = mutableStateOf(false)

    // PIX stops polling while the app is in background
    private var isPollingPix = false
    private var isInBackground = false
    private val pixLifecycleObserver = AppLifecycleObserver { state ->
        when (state) {
            AppLifecycleState.Foreground -> {
                isInBackground = false
                if (isPollingPix && fetchStatusJob == null) startFetchStatusPolling("")
            }
            AppLifecycleState.Background -> {
                isInBackground = true
                if (isPollingPix) {
                    fetchStatusJob?.cancel()
                    fetchStatusJob = null
                }
            }
            AppLifecycleState.Inactive -> Unit
        }
    }

    // ── Express checkout ──
    /** Express methods that have no usable button, so their tabs can be hidden. */
    val unavailableButtons = mutableStateOf<Set<PaymentMethodTab>>(emptySet())
    val revolutOrderToken = mutableStateOf("")
    val revolutReturnUrl = mutableStateOf("")

    init {
        loadSession()
    }

    fun loadSession() {
        if (isSessionLoaded) return
        // Never carry the previous session's auto-refund setting over if this load fails.
        AutoRefundHandler.isEnabled = false
        val checkoutDetails = CheckoutDetailsHandler.checkoutDetails
        if (checkoutDetails.token.isEmpty()) {
            _state.value = UiState.Error("Token is empty")
            return
        }

        viewModelScope.launch {
            try {
                countryData = loadCountryData()

                val sessionResponse = repo.getSessionDetails()
                if (sessionResponse !is ApiResponse.Success) {
                    _state.value = when (sessionResponse) {
                        is ApiResponse.Error -> UiState.Error(
                            sessionResponse.errorBody ?: sessionResponse.message
                        )
                        else -> UiState.Loading
                    }
                    return@launch
                }

                val sessionData = sessionResponse.data
                AutoRefundHandler.isEnabled = sessionData.configs.autoRefundEnabled
                val responseData = sessionData.toUiModel()
                val shopper = sessionData.paymentDetails.shopper

                if (responseData.status == TransactionStatusEnum.EXPIRED || responseData.status == TransactionStatusEnum.SUCCESS || responseData.status == TransactionStatusEnum.PROCESSING) {
                    isSessionLoaded = true
                    isBoxPayAnimationLoading.value = false
                    _state.value = UiState.Success(sessionData.toUiModel())
                    return@launch
                }

                // Set user data
                val countryDetails = getPhoneNumberCodeAndCountryName(
                    shopper.deliveryAddress?.countryCode ?: "IN"
                )
                UserDataHandler.setUserPhoneAndCountryData(
                    phoneCode           = countryDetails?.isdCode,
                    countryName         = countryDetails?.fullName,
                    completePhoneNumber = shopper.phoneNumber,
                    countryCode         = shopper.deliveryAddress?.countryCode
                )
                UserDataHandler.setUniqueRef(shopper.uniqueReference)

                val instruments: List<SelectedPaymentMethod>?

                supervisorScope {
                    val instrumentsDeferred = async {
                        if (!checkoutDetails.shopperToken.isNullOrBlank())
                            repo.fetchRecommendedInstruments()
                        else null
                    }

                    // ✅ Surcharge runs and completes here before moving on
                    val surchargeJob = async {
                        fetchSurchargeAndApply(
                            amount       = responseData.totalAmount,
                            currencyCode = responseData.currencyCode
                        )
                    }

                    instruments = runCatching { instrumentsDeferred.await() }
                        .getOrNull()
                        ?.let { (it as? ApiResponse.Success)?.data?.toUiModel() }

                    // ✅ Explicitly wait for surcharge to finish
                    surchargeJob.await()
                }

                if (!instruments.isNullOrEmpty()) {
                    recommendedList.value      = instruments.filter { it.type.lowercase() == "upi" }.take(2)
                    upiRecommendedList.value   = instruments.filter { it.type.lowercase() == "upi" }
                    cardsRecommendedList.value = instruments.filter { it.type.lowercase() == "card" }
                }

                isSessionLoaded = true
                isBoxPayAnimationLoading.value = false
                _state.value = UiState.Success(sessionData.toUiModel())

                callUiAnalytics(
                    event = AnalyticsEvents.CHECKOUT_LOADED.value,
                    screenName = "MainScreenViewModel",
                    message = "Checkout loaded successfully in function load session"
                )

            } catch (e: Exception) {
                _state.value = UiState.Error(e.message ?: checkoutDetails.errorMessage)
                callUiAnalytics(
                    event = AnalyticsEvents.SDK_CRASH.value,
                    screenName = "MainScreenViewModel",
                    message = "Error in loading checkout $e"
                )
            }
        }
    }

    // ── Surcharge function — suspend so loadSession waits for it ──────────────────
    private suspend fun fetchSurchargeAndApply(
        amount: Double,
        currencyCode: String
    ) {
        val surchargeResult = runCatching {
            repo.getSurcharge(amount, currencyCode)
        }.getOrNull()
            ?.let { (it as? ApiResponse.Success)?.data?.toUiModel() }

        surchargeResult?.let {
            CheckoutDetailsHandler.setSurchargeDetails(it)
        }
    }

    fun getPhoneNumberCodeAndCountryName(countryCode: String): CountryDetailsModel? {
        return countryData[countryCode]
    }

    // In ViewModel
//    fun startSessionCountdown(sessionExpiryTimestamp: String) {
//        if (sessionExpiryTimestamp.isEmpty()) return
//        if (countdownJob?.isActive == true) return
//
//        countdownJob?.cancel()
//        countdownJob = viewModelScope.launch {
//            val expiryMillis = parseIso8601ToMillis(sessionExpiryTimestamp)  // ← no Instant ✅
//
//            while (isActive) {
//                val nowMillis = currentTimeMillis()
//                val timeDiff  = expiryMillis - nowMillis
//                sessionSeconds.value = timeDiff /1000L
//
//                if (timeDiff <= 0) {
//                    callCheckoutSessionExpireModal(transactionId = CheckoutDetailsHandler.checkoutDetails.transactionId)
//                    SDKJobHandler.cancelAll()
//                    break
//                }
//                delay(1000L)
//            }
//        }
//        SDKJobHandler.register(countdownJob!!)  // ← register ✅
//    }


    override fun onCleared() {
        clearAllData()
        super.onCleared()
    }

    /** Stops background work and resets every field to its initial value. */
    private fun clearAllData() {
        stopBackgroundWork()
        resetSharedCheckoutState()   // must run before resetCardData()
        resetSessionData()
        resetCardData()
        resetOtpData()
        resetUpiAndQrData()
        resetWebViewData()
        resetListsAndSelection()
    }

    private fun stopBackgroundWork() {
        lifecycleObserver.stop()
        pixLifecycleObserver.stop()
        stopFetchStatusPolling()
        countdownJob?.cancel()
        countdownJob = null
    }

    private fun resetSharedCheckoutState() {
        // Removes any card surcharge from the shared checkout amount
        clearSurcharge()
        CheckoutDetailsHandler.setIsWebViewVisible(false)
    }

    private fun resetSessionData() {
        _state.value = UiState.Loading
        isSessionLoaded = false
        countryData = emptyMap()
        isBoxPayAnimationLoading.value = false
        isToastVisible.value = false
    }

    private fun resetCardData() {
        // Entered details
        cardNumberText.value = ""
        cardHolderNameText.value = ""
        cardExpiryText.value = ""
        cardCvvText.value = ""
        cardNickNameText.value = ""

        // Validation
        cardNumberError.value = false
        cardHolderNameError.value = false
        cardExpiryError.value = false
        cardCvvError.value = false
        cardNumberErrorText.value = "Required"
        cardHolderNameErrorText.value = "Required"
        cardExpiryErrorText.value = "Required"
        cardCvvErrorText.value = "Required"
        cardExpiryValid.value = true
        cardValid.value = false

        // Number rules (also resets cardNumberValid and methodEnabled)
        resetCardNumberRules()
        maxCvvLength.value = 3

        // Card info
        _cardDetails.value = UiState.Loading
        lastFetchedBin = null
        cardSelectedNetwork.value = ""
        cardSelectedSpecification.value = ""
        cardSelectedIcon.value = Res.drawable.ic_card
        appliedSurcharge.value = emptyList()
        amountBeforeSurcharge.value = 0.0

        // Card UI
        isSavedCardCheckBoxClicked.value = true
        showCvvInfo.value = false
        showKnowMoreDialog.value = false
    }

    private fun resetOtpData() {
        showNativeOtpBottomSheet.value = false
        showExpiredNativeOtpBottomSheet.value = false
        cardIssuerDetails.value = ""
        cardLast4.value = ""
        minOtpLength.value = 0
        maxOtpLength.value = 0
        isNativeOtpInvalid.value = false
        isNativeOtpLoading.value = false
    }

    private fun resetUpiAndQrData() {
        upiId.value = ""
        upiIntentUrl.value = ""
        isUpiOpening.value = false
        proceedToTimer.value = false
        qrImage.value = ""
        qrTimer.value = 0
        isQRLoaded.value = false
        cpf.value = ""
        copyCode.value = null
        isQrExpired.value = false
    }

    private fun resetWebViewData() {
        showWebViewScreen.value = false
        url.value = null
        htmlString.value = null
    }

    private fun resetListsAndSelection() {
        recommendedList.value = emptyList()
        upiRecommendedList.value = emptyList()
        cardsRecommendedList.value = emptyList()
        allBanks.value = emptyList()
        netBankingSearchQuery.value = ""
        _uiState.value = UiState.Loading
        _paySelection.value = PaySelection.None
    }

    fun postUpiCollectRequest(shopperVpa : String, type : String, instrumentRef : String? = null, saveInstrument : Boolean = false) {
        viewModelScope.launch {
            isBoxPayAnimationLoading.value = true
            upiId.value = shopperVpa
            callUiAnalytics(
                event = AnalyticsEvents.PAYMENT_INITIATED.value,
                screenName = "BoxPayElementsViewModel",
                message = "Payment initiated though collect method and function is postUpiCollectRequest"
            )
            val response = repo.postUpiCollectRequest(type = type,shopperVpa = shopperVpa, instrumentRef = instrumentRef , saveInstrument = saveInstrument, surcharges = null)
            handlePaymentResponse(
                response = response,
                onSetPaymentUrl = {
                    // no op
                },
                onSetPaymentHtml = {
                    // no op
                },
                onNavigateToTimer = {
                    proceedToTimer.value = true
                },
                onOpenQr = {_,_ ->
                    // no operation
                },
                onOpenUpiIntent = {_ ->
                    // no operation
                },
                errorMessage = CheckoutDetailsHandler.checkoutDetails.errorMessage,
                setIsBoxPayAnimationVisible = {
                    stopFetchStatusPolling()
                    isBoxPayAnimationLoading.value = it
                },
                notifyComponentsHandler = {
                    deliverPaymentResult()
                }
            )
        }
    }

    fun postUpiIntentRequest(
        selectedIntent : String,
        type : String,
    ) {
        viewModelScope.launch {
            isBoxPayAnimationLoading.value = true
            callUiAnalytics(
                event = AnalyticsEvents.PAYMENT_INITIATED.value,
                screenName = "MainScreenViewModel",
                message = "Payment initiated though intent method and function is postUpiIntentRequest"
            )
            val response = repo.postUpiIntentRequest(type = type, upiApp = selectedIntent,  surcharges = null)
            handlePaymentResponse(
                response = response,
                onSetPaymentUrl = {
                    // no op
                },
                onSetPaymentHtml = {
                    // no op
                },
                onNavigateToTimer = {
                    // no operations
                },
                onOpenQr = {_, _ ->
                    // no operations
                },
                onOpenUpiIntent = {url ->
                    val decodedUrl = decodeBase64Url(url)
                    if (decodedUrl.isNotEmpty()) {
                        lifecycleObserver.start()
                        upiIntentUrl.value = decodedUrl
                    }
                },
                errorMessage = CheckoutDetailsHandler.checkoutDetails.errorMessage,
                setIsBoxPayAnimationVisible = {
                    stopFetchStatusPolling()
                    isBoxPayAnimationLoading.value = it
                },
                notifyComponentsHandler = {
                    deliverPaymentResult()
                }
            )
        }
    }

    @OptIn(ExperimentalEncodingApi::class)
    fun decodeBase64Url(base64String: String): String {
        try {
            val decodedBytes = Base64.decode(base64String)
            return decodedBytes.decodeToString()
        } catch (error : Exception) {
            CheckoutDetailsHandler.setSessionFailed()
            return error.toString()
        }
    }

    fun callFetchStatus(inquiryResult : String) {
        viewModelScope.launch {
            CheckoutDetailsHandler.setInquiryToken(inquiryResult)
            isBoxPayAnimationLoading.value = true
            fetchStatusWithAutoRefund(
                fetchStatusRepo = fetchStatusRepo,
                setIsBoxPayAnimationVisible = {
                    isBoxPayAnimationLoading.value = it
                },
                onAutoRetry = {
                    CheckoutDetailsHandler.showAutoRetryDropDown { autoRetryInitiatePayment() }
                    isBoxPayAnimationLoading.value = false
                },
                notifyComponentsHandler = {
                    deliverPaymentResult()
                }
            )
        }
    }

    fun autoRetryInitiatePayment() {
        viewModelScope.launch {
            isBoxPayAnimationLoading.value = true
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
                errorMessage = CheckoutDetailsHandler.checkoutDetails.errorMessage,
                setIsBoxPayAnimationVisible = {
                    isBoxPayAnimationLoading.value = it
                },
                notifyComponentsHandler = {
                    deliverPaymentResult()
                }
            )
        }
    }

    /** See CardScreenViewModel.callUpiCollectFetchStatue: [autoRefundOnPending] is for native OTP. */
    fun callUpiCollectFetchStatue(inquiryResult : String, autoRefundOnPending : Boolean = false) {
        viewModelScope.launch {
            CheckoutDetailsHandler.setInquiryToken(inquiryResult)
            if (autoRefundOnPending) {
                fetchStatusWithAutoRefund(
                    fetchStatusRepo = fetchStatusRepo,
                    setIsBoxPayAnimationVisible = {
                        stopFetchStatusPolling()
                        isBoxPayAnimationLoading.value = it
                    },
                    onAutoRetry = {},
                    notifyComponentsHandler = { deliverPaymentResult() },
                    isPollingFlow = true
                )
                return@launch
            }
            val response = fetchStatusRepo.fetchStatus()
            handleUpiCollectFetchStatus(
                response = response,
                setIsBoxPayAnimationVisible = {
                    stopFetchStatusPolling()
                    isBoxPayAnimationLoading.value = it
                },
                notifyComponentsHandler = {
                    deliverPaymentResult()
                }
            )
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

    /** See MainScreenViewModel.onUpiWindowEnded. */
    fun onUpiWindowEnded() {
        if (!AutoRefundHandler.isEnabled || AutoRefundHandler.isRunning) return
        viewModelScope.launch {
            fetchStatusWithAutoRefund(
                fetchStatusRepo = fetchStatusRepo,
                setIsBoxPayAnimationVisible = {
                    stopFetchStatusPolling()
                    isBoxPayAnimationLoading.value = it
                },
                onAutoRetry = {},
                notifyComponentsHandler = { deliverPaymentResult() },
                isPollingFlow = true
            )
        }
    }

    fun stopFetchStatusPolling() {
        isPollingPix = false
        fetchStatusJob?.cancel()
        fetchStatusJob = null
    }

    fun postSavedCardRequest(instrumentRef : String, isSICheckboxChecked : Boolean) {
        viewModelScope.launch {
            isBoxPayAnimationLoading.value = true
            callUiAnalytics(
                event = AnalyticsEvents.PAYMENT_INITIATED.value,
                screenName = "MainScreenViewModel",
                message = "Payment initiated though saved card method and function is postSavedCardRequest"
            )
            val response = repo.postSavedCardRequest(instrumentRef = instrumentRef, isSICheckboxChecked = isSICheckboxChecked, isPaidUsingSwipeToPay = false )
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
                    isBoxPayAnimationLoading.value = false
                },
                setIsBoxPayAnimationVisible = {
                    stopFetchStatusPolling()
                    isBoxPayAnimationLoading.value = it
                                              },
                errorMessage = CheckoutDetailsHandler.checkoutDetails.errorMessage,
                notifyComponentsHandler = {
                    deliverPaymentResult()
                }
            )
        }
    }
    fun setWebViewScreen(boolean: Boolean) {
        showWebViewScreen.value = boolean
        if (!boolean) {
            // The next payment must not reload this page
            url.value = ""
            htmlString.value = ""
        }
        CheckoutDetailsHandler.setIsWebViewVisible(boolean)
        if (!boolean) {
            // The next payment must not reopen this page
            url.value = ""
            htmlString.value = ""
        }
    }

    fun onClickDeleteSavedCard(id : String) {
        viewModelScope.launch {
            isBoxPayAnimationLoading.value = true
            callUiAnalytics(
                event = AnalyticsEvents.PAYMENT_INSTRUMENT_PROVIDED.value,
                screenName = "BoxPayElementsViewModel",
                message = "Card deleted in function onClickDeleteSavedCard"
            )
            val response = repo.deleteSavedCard(id, "Card")
            when(response) {
                is ApiResponse.Success -> {
                    isBoxPayAnimationLoading.value = false
                    cardsRecommendedList.value = cardsRecommendedList.value.filter { it.id != id }
                }
                is ApiResponse.Error -> {
                    isBoxPayAnimationLoading.value = false
                    isToastVisible.value = true
                }
                else -> {}
            }
        }
    }

//    fun stopSessionCountDown() {
//        countdownJob?.cancel()
//        countdownJob = null
//    }

    fun callUiAnalytics(
        event : String,
        screenName : String,
        message : String
    ) {
        viewModelScope.launch {
            analyticsRepo.callUiAnalytics(event, screenName, message)
        }
    }

    fun postUPIQrRequest(
        type : String
    ) {
        viewModelScope.launch {
            stopFetchStatusPolling()
            isBoxPayAnimationLoading.value = true
            callUiAnalytics(
                event = AnalyticsEvents.PAYMENT_INITIATED.value,
                screenName = "MainScreenViewModel",
                message = "Payment initiated though QR method and function is postUPIQrRequest"
            )
            val response = repo.postUPIQrRequest(type = type,  surcharges = null)
            handlePaymentResponse(
                response = response,
                onSetPaymentUrl = {
                    // no op
                },
                onSetPaymentHtml = {
                    // no op
                },
                onNavigateToTimer = {
                    // no operations
                },
                onOpenQr = {image, expiry ->
                    // no operations
                    qrImage.value = image
                    qrTimer.value = expiry
                    startFetchStatusPolling("")
                    isBoxPayAnimationLoading.value = false
                },
                onOpenUpiIntent = {url ->
                    val decodedUrl = decodeBase64Url(url)
                    if (decodedUrl.isNotEmpty()) {
                        lifecycleObserver.start()
                        upiIntentUrl.value = decodedUrl
                    }
                },
                errorMessage = CheckoutDetailsHandler.checkoutDetails.errorMessage,
                setIsBoxPayAnimationVisible = {
                    isBoxPayAnimationLoading.value = it
                },
                notifyComponentsHandler = {
                    deliverPaymentResult()
                }
            )
        }
    }

    fun removeQRFromView() {
        stopFetchStatusPolling()
        qrTimer.value = 0
        qrImage.value = ""
        copyCode.value = null
        isQrExpired.value = false
    }

    fun postAdditionalRequest(instrumentType: String) {
        viewModelScope.launch {
            removeQRFromView()
            isBoxPayAnimationLoading.value = true
            callUiAnalytics(
                event = AnalyticsEvents.PAYMENT_INITIATED.value,
                screenName = "BoxPayElementsViewModel",
                message = "Payment initiated through $instrumentType and function is postAdditionalRequest"
            )
            val isPix = isPixInstrument(instrumentType)
            if (isPix) UserDataHandler.setCpfNumber(formatCpf(cpf.value))
            val response = otherPaymentMethodRepo.initiatePayment(instrumentType, "", "", null)
            if (isPix) UserDataHandler.setCpfNumber(null)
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
                onOpenQr = { image, expiry ->
                    qrImage.value = image
                    qrTimer.value = expiry
                    isBoxPayAnimationLoading.value = false
                    if (isPix) {
                        isPollingPix = true
                        pixLifecycleObserver.start()
                        // The answer can arrive after the app has left; polling then waits
                        if (!isInBackground) startFetchStatusPolling("")
                        viewModelScope.launch { copyCode.value = decodeQrCode(image) }
                    } else {
                        startFetchStatusPolling("")
                    }
                },
                onOpenUpiIntent = {
                    // no operation
                },
                errorMessage = CheckoutDetailsHandler.checkoutDetails.errorMessage,
                setIsBoxPayAnimationVisible = {
                    isBoxPayAnimationLoading.value = it
                },
                notifyComponentsHandler = {
                    deliverPaymentResult()
                }
            )
        }
    }

    /** Polling carries on, to catch a payment made just before the QR ran out. */
    fun onQrExpired() {
        qrImage.value = ""
        copyCode.value = null
        isQrExpired.value = true
        onUpiWindowEnded()
    }

    fun onWebViewDismissed() {
        // Stop any webview-related polling or pending state
        setWebViewScreen(false)
    }

    fun submitOtp(otp : String,isTestEnv: Boolean) {
        isNativeOtpInvalid.value = false
        isNativeOtpLoading.value = true
        viewModelScope.launch {
            val response = cardRepo.submitOtp(otp, CheckoutDetailsHandler.transactionFlow.value.second, isTestEnv)
            when (response) {
                is ApiResponse.Success -> {
                    val data = response.data
                    if(data.success) {
                        showNativeOtpBottomSheet.value = false
                        isBoxPayAnimationLoading.value = true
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
            val response = cardRepo.resendOtp( CheckoutDetailsHandler.transactionFlow.value.second, isTestEnv)
            isNativeOtpLoading.value = false
            when (response) {
                else -> {
                    // no op
                }
            }
        }
    }

    fun onUPITimerBottomSheetDismissed() {
        proceedToTimer.value = false
        upiId.value = ""
    }

    fun cancelNativeOtpTransaction() {
        viewModelScope.launch {
            isBoxPayAnimationLoading.value = true
            val checkoutDetails = CheckoutDetailsHandler.checkoutDetails
            val response = cardRepo.cancelNativeOtpTransaction(checkoutDetails.transactionId)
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
                    isBoxPayAnimationLoading.value = it
                },
                notifyComponentsHandler = {
                    deliverPaymentResult()
                }
            )
        }
    }

    fun fetchCardDetails(cardNumber : String, isTestEnv: Boolean) {
        viewModelScope.launch {
            val response = cardRepo.getCardDetails(cardNumber)
            // Ignore a reply for a card that is no longer in the field.
            if (cardNumber != lastFetchedBin) return@launch
            when(response) {
                is ApiResponse.Success -> {
                    val data = response.data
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
            isBoxPayAnimationLoading.value = true
            val response = cardRepo.postCardDetails(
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
                    isBoxPayAnimationLoading.value = false
                },
                setIsBoxPayAnimationVisible = {isBoxPayAnimationLoading.value = it},
                errorMessage = CheckoutDetailsHandler.checkoutDetails.errorMessage,
                cardEncryption = CardEncryption(
                    number = cardNumberText.value,
                    expiryMonth = cardExpiryText.value.take(2),
                    expiryYear = "20${cardExpiryText.value.drop(2)}",
                    holderName = cardHolderNameText.value,
                    cvv = cardCvvText.value
                ),
                notifyComponentsHandler = {
                    deliverPaymentResult()
                }
            )
        }
    }

    fun formatExpiryForApi(expiry: String): String {
        if (expiry.length != 4) return ""
        val month = expiry.take(2)       // "05"
        val year  = "20${expiry.drop(2)}" // "30" → "2030"
        return "$year-$month"            // "2030-05"
    }

    private var banksListJob: Job? = null

    fun loadBanksList(type : String) {
        // The three list tabs share this state: drop the previous tab's request and list
        banksListJob?.cancel()
        _uiState.value = UiState.Loading
        allBanks.value = emptyList()
        netBankingSearchQuery.value = ""
        banksListJob = viewModelScope.launch {
            val checkoutDetails = CheckoutDetailsHandler.checkoutDetails
            _uiState.value = when (val response = otherPaymentMethodRepo.getPaymentMethods(
                amount = if (checkoutDetails.appliedOfferId.isNullOrBlank()) checkoutDetails.amount else null,
                offerId = checkoutDetails.appliedOfferId
            )) {
                is ApiResponse.Error -> {
                    UiState.Error(response.message)
                }
                ApiResponse.Loading -> {
                    UiState.Loading
                }
                is ApiResponse.Success -> {
                    allBanks.value = response.data.toUiModel(type)
                    UiState.Success(response.data.toUiModel(type))
                }
            }
        }
    }

    fun onSearch(text: String) {
        netBankingSearchQuery.value = text

        val filtered = if (text.isBlank()) {
            allBanks.value
        } else {
            allBanks.value.filter {
                it.displayName.trim()
                    .contains(text.trim(), ignoreCase = true)
            }
        }

        _uiState.value = UiState.Success(filtered)
    }

    fun postOtherRequest(instrumentValue: String, type: String) {
        viewModelScope.launch {
            callUiAnalytics(
                event = AnalyticsEvents.PAYMENT_INITIATED.value,
                screenName = "$type viewmodel in elements",
                message = "payment initiated"
            )
            isBoxPayAnimationLoading.value = true
            val response = otherPaymentMethodRepo.initiatePayment(
                instrumentDetails = instrumentValue,
                paymentType = type,
                token = CheckoutDetailsHandler.checkoutDetails.token,
                surcharges = null
            )
            handlePaymentResponse(
                response = response,
                onSetPaymentHtml = {html ->
                    url.value = html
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
                    htmlString.value = responseUrl
                    setWebViewScreen(true)
                },
                setIsBoxPayAnimationVisible = {isBoxPayAnimationLoading.value = it},
                errorMessage = CheckoutDetailsHandler.checkoutDetails.errorMessage,
                notifyComponentsHandler = {
                    deliverPaymentResult()
                }
            )
        }
    }

    /** Sends a Google Pay, Apple Pay, Affirm or Revolut Pay express payment to BoxPay. */
    fun postExpressPayment(
        instrumentDetails: String,
        paymentType: String,
        token: String,
        surchargeList: List<String>?
    ) {
        viewModelScope.launch {
            isBoxPayAnimationLoading.value = true
            callUiAnalytics(
                event = AnalyticsEvents.PAYMENT_INITIATED.value,
                screenName = "BoxPayElementsViewModel",
                message = "Express checkout payment initiated with $instrumentDetails"
            )
            val response = otherPaymentMethodRepo.initiatePayment(
                instrumentDetails = instrumentDetails,
                paymentType = paymentType,
                token = token,
                surcharges = surchargeList
            )
            handlePaymentResponse(
                response = response,
                onSetPaymentHtml = { html ->
                    htmlString.value = html
                    setWebViewScreen(true)
                },
                onSetPaymentUrl = { responseUrl ->
                    url.value = responseUrl
                    setWebViewScreen(true)
                },
                onRevolutPay = { orderToken, returnUrl ->
                    revolutReturnUrl.value = returnUrl
                    revolutOrderToken.value = orderToken
                },
                setIsBoxPayAnimationVisible = { isBoxPayAnimationLoading.value = it },
                errorMessage = CheckoutDetailsHandler.checkoutDetails.errorMessage,
                notifyComponentsHandler = { deliverPaymentResult() }
            )
        }
    }

    /** Same filter as the full checkout, so the codes sent match the amount shown in the wallet sheet. */
    fun resolveExpressSurchargeList(method: String, isTablet: Boolean): List<String>? =
        expressSurchargeCodes(CheckoutDetailsHandler.surchargeDetailsFlow.value, method, isTablet)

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


    // ─────────────────────────────────────────────────────────────────────────────
// Merchant-button support (Elements embedded mode)
// Tabs report what's currently selected; isPayable/submit derive from it.
// ─────────────────────────────────────────────────────────────────────────────

    /** What the user has currently chosen to pay with, per active tab. */
    sealed interface PaySelection {
        data object None : PaySelection
        data class UpiCollect(val vpa: String) : PaySelection
        data class UpiIntent(val selectedIntent: String) : PaySelection
        data object Card : PaySelection                                  // validity read from cardValid
        data class Instrument(val value: String, val type: String) : PaySelection  // bank/wallet/bnpl
        data class SavedUpi(val instrumentRef: String, val vpa: String) : PaySelection
        data class SavedCard(val instrumentRef: String) : PaySelection
        data class Additional(val instrumentType: String) : PaySelection // PayNow, PIX
    }

    private val _paySelection = MutableStateFlow<PaySelection>(PaySelection.None)

    /** Drives the merchant's button enabled-state. */
    val isPayable: StateFlow<Boolean> =
        combine(_paySelection, cardValidFlow(), snapshotFlow { cpf.value to qrImage.value }) { selection, cardOk, (cpfDigits, qr) ->
            when (selection) {
                is PaySelection.None         -> false
                is PaySelection.UpiCollect   -> selection.vpa.trim().isNotEmpty() && upiRegex.matches(selection.vpa)
                is PaySelection.UpiIntent -> selection.selectedIntent.isNotBlank()
                is PaySelection.Card         -> cardOk
                is PaySelection.Instrument   -> selection.value.isNotBlank()
                is PaySelection.SavedUpi     -> selection.instrumentRef.isNotBlank()
                is PaySelection.SavedCard    -> selection.instrumentRef.isNotBlank()
                is PaySelection.Additional   -> qr.isEmpty() &&
                        (!isPixInstrument(selection.instrumentType) || cpfDigits.length == CPF_LENGTH)
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    /** Called by each tab whenever its selection/validity changes. */
    fun setPaySelection(selection: PaySelection) {
        _paySelection.value = selection
    }

    /** Triggered by the merchant's pay button via the controller. */
    fun submitSelectedInstrument() {
        when (val selection = _paySelection.value) {
            is PaySelection.None -> {
                // nothing selected — no-op (button should be disabled anyway)
            }
            is PaySelection.UpiIntent ->
                postUpiIntentRequest(selectedIntent = selection.selectedIntent, type = "upi/intent")
            is PaySelection.UpiCollect ->
                postUpiCollectRequest(shopperVpa = selection.vpa, type = "upi/collect")
            is PaySelection.Card -> {
                val surchargeList = resolveSurchargeList( "card", cardSelectedNetwork.value, cardSelectedSpecification.value)
                postCardRequest(isSICheckBoxClicked = isSavedCardCheckBoxClicked.value, surchargeList)
            }
            is PaySelection.Instrument ->
                postOtherRequest(instrumentValue = selection.value, type = selection.type)
            is PaySelection.SavedUpi ->
                postUpiCollectRequest(
                    shopperVpa = selection.vpa,
                    type = "upi/collect",
                    instrumentRef = selection.instrumentRef
                )
            is PaySelection.SavedCard ->
                postSavedCardRequest(
                    instrumentRef = selection.instrumentRef,
                    isSICheckboxChecked = isSavedCardCheckBoxClicked.value
                )
            is PaySelection.Additional -> postAdditionalRequest(selection.instrumentType)
        }
    }

    fun deliverPaymentResult() {
        val (status, transactionId) = CheckoutDetailsHandler.transactionFlow.value
        val inquiryToken = CheckoutDetailsHandler.inquiryTokenFlow.value

        // ✅ Notify after reset
        SDKPaymentResponseHandler.notifyResult(
            result = SDKPaymentResponse(
                status = status,
                transactionId = transactionId,
                inquiryToken = inquiryToken
            )
        )
    }

    fun postEditSavedCard(
        instrumentRef: String,
        newNickName: String,
        onResult: (success: Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val response = repo.editSavedCard(newNickName, instrumentRef)
            if (response is ApiResponse.Success) {
                // Prefer the name the server stored, in case it normalised the value
                val savedName = response.data.cardNickName?.takeIf { it.isNotBlank() } ?: newNickName
                cardsRecommendedList.value = cardsRecommendedList.value.withDisplayName(instrumentRef, savedName)
                recommendedList.value = recommendedList.value.withDisplayName(instrumentRef, savedName)
                onResult(true)
            } else {
                onResult(false)
            }
        }
    }

    fun nativeOtpPageExpired() {
        val checkoutDetails = CheckoutDetailsHandler.checkoutDetails
        showExpiredNativeOtpBottomSheet.value = true // not checking the response because technically this api should pass everytime and as the timer expired so need to initiate the new transaction.
        viewModelScope.launch {
            cardRepo.expireNativeOtpTransaction(checkoutDetails.transactionId)
        }
    }
}