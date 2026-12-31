package com.crossplatform.sdk.presentation.viewmodel

import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.crossplatform.sdk.data.handler.CheckoutDetailsHandler
import com.crossplatform.sdk.data.handler.UserDataHandler
import com.crossplatform.sdk.data.model.AnalyticsEvents
import com.crossplatform.sdk.domain.model.AppLifecycleState
import com.crossplatform.sdk.domain.model.PayNowUiState
import com.crossplatform.sdk.domain.model.formatCpf
import com.crossplatform.sdk.domain.repo.CallUIAnalyticsRepo
import com.crossplatform.sdk.domain.repo.FetchStatusRepo
import com.crossplatform.sdk.domain.repo.OtherPaymentMethodRepo
import com.crossplatform.sdk.presentation.AppLifecycleObserver
import com.crossplatform.sdk.presentation.decodeQrCode
import com.crossplatform.sdk.presentation.qrMethodSurcharges
import com.crossplatform.sdk.presentation.sharedContext.AutoRefundHandler
import com.crossplatform.sdk.presentation.sharedContext.fetchStatusWithAutoRefund
import com.crossplatform.sdk.presentation.sharedContext.handlePaymentResponse
import com.crossplatform.sdk.presentation.sharedContext.handleUpiCollectFetchStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Works like PayNow, but asks for a CPF first and stops polling while the app is in background. */
internal class PixScreenViewModel(
    private val repo: OtherPaymentMethodRepo,
    private val analyticsRepo: CallUIAnalyticsRepo,
    private val fetchStatusRepo: FetchStatusRepo
) : ViewModel() {

    /** Digits only. */
    val cpf = mutableStateOf("")
    /** The "copia e cola" code, read from the QR. */
    val copyCode = mutableStateOf<String?>(null)

    private val _qrState = MutableStateFlow<PayNowUiState?>(null)
    val qrState: StateFlow<PayNowUiState?> get() = _qrState
    val isLoading = MutableStateFlow(false)
    val showWebview = MutableStateFlow(false)
    val url = mutableStateOf<String?>(null)
    val htmlString = mutableStateOf<String?>(null)

    private var fetchStatusJob: Job? = null
    private var isPollingIntended = false
    private var isInBackground = false

    // iOS also reports Inactive (notification shade, app switcher): the checkout is still there
    val lifecycleObserver = AppLifecycleObserver { state ->
        when (state) {
            AppLifecycleState.Foreground -> {
                isInBackground = false
                resumePolling()
            }
            AppLifecycleState.Background -> {
                isInBackground = true
                pausePolling()
            }
            AppLifecycleState.Inactive -> Unit
        }
    }

    fun pay(instrumentType: String) {
        isLoading.value = true
        viewModelScope.launch {
            analyticsRepo.callUiAnalytics(
                AnalyticsEvents.PAYMENT_INITIATED.value, "PixScreenViewModel", "payment initiated"
            )
            UserDataHandler.setCpfNumber(formatCpf(cpf.value))
            val response = repo.initiatePayment(instrumentType, "", "", resolveSurchargeList())
            UserDataHandler.setCpfNumber(null)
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
                onOpenQr = { image, expirySec ->
                    isLoading.value = false
                    _qrState.value = PayNowUiState.Ready(image, expirySec)
                    startPolling()
                    viewModelScope.launch { copyCode.value = decodeQrCode(image) }
                },
                onOpenUpiIntent = {
                    // no operation
                },
                errorMessage = CheckoutDetailsHandler.checkoutDetails.errorMessage,
                setIsBoxPayAnimationVisible = {
                    stopPolling()
                    isLoading.value = it
                }
            )
        }
    }

    /** "Change CPF", or leaving the screen. */
    fun removeQr() {
        stopPolling()
        _qrState.value = null
        copyCode.value = null
    }

    fun markExpired() {
        _qrState.value = PayNowUiState.Expired
        copyCode.value = null
        // Same as PayNow: if still PENDING and auto refund is enabled, run the countdown
        if (!AutoRefundHandler.isEnabled || AutoRefundHandler.isRunning) return
        viewModelScope.launch {
            fetchStatusWithAutoRefund(
                fetchStatusRepo = fetchStatusRepo,
                setIsBoxPayAnimationVisible = {
                    stopPolling()
                    isLoading.value = it
                },
                onAutoRetry = {},
                isPollingFlow = true
            )
        }
    }

    private fun startPolling() {
        stopPolling()
        isPollingIntended = true
        resumePolling()
    }

    /** Checks at once, then every 4 seconds. Does nothing while the app is in background. */
    private fun resumePolling() {
        if (!isPollingIntended || isInBackground || fetchStatusJob != null) return
        fetchStatusJob = viewModelScope.launch {
            while (isActive) {
                callFetchStatus("")
                delay(4000L)
            }
        }
    }

    private fun pausePolling() {
        fetchStatusJob?.cancel()
        fetchStatusJob = null
    }

    private fun stopPolling() {
        isPollingIntended = false
        pausePolling()
    }

    fun callFetchStatus(inquiryResult: String) {
        viewModelScope.launch {
            CheckoutDetailsHandler.setInquiryToken(inquiryResult)
            val response = fetchStatusRepo.fetchStatus()
            handleUpiCollectFetchStatus(
                response = response,
                setIsBoxPayAnimationVisible = {
                    isLoading.value = it
                    stopPolling()
                }
            )
        }
    }

    fun setWebViewScreen(visible: Boolean) {
        showWebview.value = visible
        CheckoutDetailsHandler.setIsWebViewVisible(visible)
    }

    fun onWebViewClosed(inquiryResult: String?) {
        callFetchStatus(inquiryResult ?: "")
        setWebViewScreen(false)
    }

    private fun resolveSurchargeList(): List<String>? =
        qrMethodSurcharges(CheckoutDetailsHandler.checkoutDetails.surchargeDetails, "pix")
            .map { it.surchargeCode }
            .ifEmpty { null }

    override fun onCleared() {
        lifecycleObserver.stop()
        stopPolling()
        super.onCleared()
    }
}
