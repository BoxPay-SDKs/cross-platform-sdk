package com.crossplatform.sdk.fakes

import kotlinx.coroutines.CompletableDeferred
import com.crossplatform.sdk.data.ApiResponse
import com.crossplatform.sdk.data.model.AnalyticsResponse
import com.crossplatform.sdk.data.model.AppliedOfferResponse
import com.crossplatform.sdk.data.model.AutoRefundTimerResponse
import com.crossplatform.sdk.data.model.FetchCardDetails
import com.crossplatform.sdk.data.model.FetchSavedAddress
import com.crossplatform.sdk.data.model.FetchStatusResponse
import com.crossplatform.sdk.data.model.FetchSurchargeResponse
import com.crossplatform.sdk.data.model.InstantOfferResponse
import com.crossplatform.sdk.data.model.PaymentMethod
import com.crossplatform.sdk.data.model.PaymentMethodPostResponse
import com.crossplatform.sdk.data.model.RecommendedInstrumentsResponse
import com.crossplatform.sdk.data.model.RemainingAttempt
import com.crossplatform.sdk.data.model.SessionDetails
import com.crossplatform.sdk.data.model.NativeOtpResponse
import com.crossplatform.sdk.domain.repo.AddressScreenRepo
import com.crossplatform.sdk.domain.repo.CallUIAnalyticsRepo
import com.crossplatform.sdk.domain.repo.CardScreenRepo
import com.crossplatform.sdk.domain.repo.FetchStatusRepo
import com.crossplatform.sdk.domain.repo.InstantOfferRepo
import com.crossplatform.sdk.domain.repo.MainScreenRepo
import com.crossplatform.sdk.domain.repo.OtherPaymentMethodRepo

/**
 * Lightweight, fully-controllable fakes for the repo interfaces consumed by
 * view models. Keeping these as hand-written fakes (rather than a mocking
 * framework) keeps them usable from commonTest, i.e. runnable on every KMP
 * target rather than only the JVM/Android target.
 */

internal class FakeCardScreenRepo : CardScreenRepo {
    var getCardDetailsResult: ApiResponse<FetchCardDetails> = ApiResponse.Loading
    var postCardDetailsResult: ApiResponse<PaymentMethodPostResponse> = ApiResponse.Loading
    var submitOtpResult: ApiResponse<NativeOtpResponse> = ApiResponse.Loading
    var resendOtpResult: ApiResponse<NativeOtpResponse> = ApiResponse.Loading
    var cancelTransactionResult: ApiResponse<PaymentMethodPostResponse> = ApiResponse.Loading
    var expireTransactionResult: ApiResponse<PaymentMethodPostResponse> = ApiResponse.Loading
    var expireCallCount: Int = 0
    /** Set this to keep the expire call pending until the test completes it. */
    var expireGate: CompletableDeferred<Unit>? = null
    var lastExpireTransactionId: String? = null

    var lastGetCardDetailsCardNumber: String? = null
    var beforeCardDetailsReturns: (suspend () -> Unit)? = null
    var lastPostCardDetailsSurcharges: List<String>? = null
    var postCardDetailsCallCount: Int = 0

    override suspend fun getCardDetails(cardNumber: String): ApiResponse<FetchCardDetails> {
        lastGetCardDetailsCardNumber = cardNumber
        val result = getCardDetailsResult
        beforeCardDetailsReturns?.invoke()   // lets a test delay a reply
        return result
    }

    override suspend fun postCardDetails(
        type: String,
        cardNumber: String,
        cvv: String,
        cardName: String,
        expiry: String,
        nickName: String?,
        isSaveInstrumentCheckboxClicked: Boolean,
        isSICheckboxClicked: Boolean?,
        surcharges: List<String>?
    ): ApiResponse<PaymentMethodPostResponse> {
        postCardDetailsCallCount++
        lastPostCardDetailsSurcharges = surcharges
        return postCardDetailsResult
    }

    override suspend fun submitOtp(
        otp: String,
        transactionId: String,
        isTestEnv: Boolean
    ): ApiResponse<NativeOtpResponse> = submitOtpResult

    override suspend fun resendOtp(
        transactionId: String,
        isTestEnv: Boolean
    ): ApiResponse<NativeOtpResponse> = resendOtpResult

    override suspend fun cancelNativeOtpTransaction(
        transactionId: String
    ): ApiResponse<PaymentMethodPostResponse> = cancelTransactionResult

    override suspend fun expireNativeOtpTransaction(
        transactionId: String
    ): ApiResponse<PaymentMethodPostResponse> {
        expireCallCount++
        lastExpireTransactionId = transactionId
        expireGate?.await()
        return expireTransactionResult
    }
}

internal class FakeFetchStatusRepo : FetchStatusRepo {
    var fetchStatusResult: ApiResponse<FetchStatusResponse> = ApiResponse.Loading
    var autoRetryResult: ApiResponse<PaymentMethodPostResponse> = ApiResponse.Loading

    /** Responses returned one by one (before falling back to [fetchStatusResult]). */
    val fetchStatusQueue = ArrayDeque<ApiResponse<FetchStatusResponse>>()

    var fetchStatusCallCount: Int = 0
    var lastAutoRetryTransactionId: String? = null
    var startAutoRefundTimerResult: ApiResponse<AutoRefundTimerResponse> = ApiResponse.Loading
    var lastAutoRefundTransactionId: String? = null

    override suspend fun fetchStatus(): ApiResponse<FetchStatusResponse> {
        fetchStatusCallCount++
        if (fetchStatusQueue.isNotEmpty()) return fetchStatusQueue.removeFirst()
        return fetchStatusResult
    }

    override suspend fun autoRetryInitiatePayment(transactionId: String): ApiResponse<PaymentMethodPostResponse> {
        lastAutoRetryTransactionId = transactionId
        return autoRetryResult
    }

    override suspend fun startAutoRefundTimer(transactionId: String): ApiResponse<AutoRefundTimerResponse> {
        lastAutoRefundTransactionId = transactionId
        return startAutoRefundTimerResult
    }
}

internal class FakeCallUIAnalyticsRepo : CallUIAnalyticsRepo {
    var result: ApiResponse<AnalyticsResponse> = ApiResponse.Loading
    val events = mutableListOf<Triple<String, String, String>>()

    override suspend fun callUiAnalytics(
        uiEvent: String,
        screenName: String,
        message: String
    ): ApiResponse<AnalyticsResponse> {
        events += Triple(uiEvent, screenName, message)
        return result
    }
}

internal class FakeOtherPaymentMethodRepo : OtherPaymentMethodRepo {
    var getPaymentMethodsResult: ApiResponse<List<PaymentMethod>> = ApiResponse.Loading
    var initiatePaymentResult: ApiResponse<PaymentMethodPostResponse> = ApiResponse.Loading
    var initiateEMIPaymentResult: ApiResponse<PaymentMethodPostResponse> = ApiResponse.Loading

    var lastGetPaymentMethodsAmount: Double? = null
    var beforePaymentMethodsReturns: (suspend () -> Unit)? = null   // lets a test delay a reply
    var lastGetPaymentMethodsOfferId: String? = null
    var lastInitiateEMIPaymentDuration: Int? = null
    var lastInstrumentDetails: String? = null
    var lastPaymentType: String? = null
    var lastToken: String? = null
    var lastSurcharges: List<String>? = null

    override suspend fun getPaymentMethods(amount: Double?, offerId: String?): ApiResponse<List<PaymentMethod>> {
        lastGetPaymentMethodsAmount = amount
        lastGetPaymentMethodsOfferId = offerId
        val result = getPaymentMethodsResult
        beforePaymentMethodsReturns?.invoke()
        return result
    }

    override suspend fun initiatePayment(
        instrumentDetails: String,
        paymentType: String,
        token: String,
        surcharges: List<String>?
    ): ApiResponse<PaymentMethodPostResponse> {
        lastInstrumentDetails = instrumentDetails
        lastPaymentType = paymentType
        lastToken = token
        lastSurcharges = surcharges
        return initiatePaymentResult
    }

    override suspend fun initiateEMIPayment(
        cardNumber: String,
        expiryDate: String,
        cvv: String,
        holderName: String,
        cardType: String?,
        offerCode: String?,
        duration: Int?,
        provider: String?,
        surcharges: List<String>?
    ): ApiResponse<PaymentMethodPostResponse> {
        lastInitiateEMIPaymentDuration = duration
        return initiateEMIPaymentResult
    }
}

internal class FakeMainScreenRepo : MainScreenRepo {
    var sessionDetailsResult: ApiResponse<SessionDetails> = ApiResponse.Loading
    var remainingAttemptsResult: ApiResponse<List<RemainingAttempt>> = ApiResponse.Loading
    var upiIntentResult: ApiResponse<PaymentMethodPostResponse> = ApiResponse.Loading
    var upiCollectResult: ApiResponse<PaymentMethodPostResponse> = ApiResponse.Loading
    var recommendedInstrumentsResult: ApiResponse<List<RecommendedInstrumentsResponse>> = ApiResponse.Loading
    var savedCardPostResult: ApiResponse<PaymentMethodPostResponse> = ApiResponse.Loading
    var surchargeResult: ApiResponse<FetchSurchargeResponse> = ApiResponse.Loading
    var deleteSavedCardResult: ApiResponse<List<RecommendedInstrumentsResponse>> = ApiResponse.Loading
    var upiQrResult: ApiResponse<PaymentMethodPostResponse> = ApiResponse.Loading
    var editSavedCardResult: ApiResponse<RecommendedInstrumentsResponse> = ApiResponse.Loading

    var lastEditedNickName: String? = null
    var lastEditedInstrumentRef: String? = null
    var lastUpiCollectVpa: String? = null
    var lastSavedCardSwipeToPay: Boolean? = null
    var lastSavedCardSurcharges: List<String>? = null

    override suspend fun getSessionDetails(): ApiResponse<SessionDetails> = sessionDetailsResult

    override suspend fun getRemainingAttempts(): ApiResponse<List<RemainingAttempt>> = remainingAttemptsResult

    override suspend fun postUpiIntentRequest(
        type: String,
        upiApp: String,
        surcharges: List<String>?
    ): ApiResponse<PaymentMethodPostResponse> = upiIntentResult

    override suspend fun postUpiCollectRequest(
        type: String,
        instrumentRef: String?,
        shopperVpa: String?,
        saveInstrument: Boolean,
        surcharges: List<String>?
    ): ApiResponse<PaymentMethodPostResponse> {
        lastUpiCollectVpa = shopperVpa
        return upiCollectResult
    }

    override suspend fun fetchRecommendedInstruments(): ApiResponse<List<RecommendedInstrumentsResponse>> =
        recommendedInstrumentsResult

    override suspend fun postSavedCardRequest(instrumentRef: String, isSICheckboxChecked: Boolean, isPaidUsingSwipeToPay: Boolean, surcharges: List<String>?): ApiResponse<PaymentMethodPostResponse> {
        lastSavedCardSwipeToPay = isPaidUsingSwipeToPay
        lastSavedCardSurcharges = surcharges
        return savedCardPostResult
    }

    override suspend fun getSurcharge(amount: Double, currencyCode: String): ApiResponse<FetchSurchargeResponse> =
        surchargeResult

    override suspend fun deleteSavedCard(id: String, type: String): ApiResponse<List<RecommendedInstrumentsResponse>> = deleteSavedCardResult

    override suspend fun postUPIQrRequest(type: String, surcharges: List<String>?): ApiResponse<PaymentMethodPostResponse> = upiQrResult

    override suspend fun editSavedCard(newNickName: String, instrumentRef: String): ApiResponse<RecommendedInstrumentsResponse> {
        lastEditedNickName = newNickName
        lastEditedInstrumentRef = instrumentRef
        return editSavedCardResult
    }
}

internal class FakeAddressScreenRepo : AddressScreenRepo {
    var savedAddressResult: ApiResponse<List<FetchSavedAddress>> = ApiResponse.Loading
    var deleteSavedAddressResult: ApiResponse<FetchSavedAddress> = ApiResponse.Loading
    var lastDeletedAddressRef: String? = null

    override suspend fun getSavedAddress(): ApiResponse<List<FetchSavedAddress>> = savedAddressResult

    override suspend fun deleteSavedAddress(addressRef: String): ApiResponse<FetchSavedAddress> {
        lastDeletedAddressRef = addressRef
        return deleteSavedAddressResult
    }
}

internal class FakeInstantOfferRepo : InstantOfferRepo {
    var offersResult: ApiResponse<List<InstantOfferResponse>> = ApiResponse.Loading
    var applyOfferResult: ApiResponse<AppliedOfferResponse> = ApiResponse.Loading
    var lastAppliedOfferIds: List<String>? = null

    override suspend fun getOffers(minAmount: Double, maxAmount: Double): ApiResponse<List<InstantOfferResponse>> =
        offersResult

    override suspend fun applyOffer(offerId: List<String>, minAmount: Double): ApiResponse<AppliedOfferResponse> {
        lastAppliedOfferIds = offerId
        return applyOfferResult
    }
}