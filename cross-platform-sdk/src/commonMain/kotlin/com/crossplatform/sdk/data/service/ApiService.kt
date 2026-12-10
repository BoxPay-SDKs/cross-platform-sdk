package com.crossplatform.sdk.data.service

import com.crossplatform.sdk.data.ApiResponse
import com.crossplatform.sdk.data.model.AnalyticsResponse
import com.crossplatform.sdk.data.model.AppliedOfferResponse
import com.crossplatform.sdk.data.model.AutoRefundTimerResponse
import com.crossplatform.sdk.data.model.FetchCardDetails
import com.crossplatform.sdk.data.model.FetchSavedAddress
import com.crossplatform.sdk.data.model.FetchStatusResponse
import com.crossplatform.sdk.data.model.FetchSurchargeResponse
import com.crossplatform.sdk.data.model.InstantOfferResponse
import com.crossplatform.sdk.data.model.NativeOtpResponse
import com.crossplatform.sdk.data.model.PaymentMethod
import com.crossplatform.sdk.data.model.PaymentMethodPostResponse
import com.crossplatform.sdk.data.model.RecommendedInstrumentsResponse
import com.crossplatform.sdk.data.model.RemainingAttempt
import com.crossplatform.sdk.data.model.SessionDetails

internal interface ApiService {
    suspend fun getSessionDetails() : ApiResponse<SessionDetails>

    suspend fun callUiAnalytics(
        uiEvent: String,
        screenName : String,
        message : String
    ) : ApiResponse<AnalyticsResponse>

    suspend fun cardPostRequest(
        type : String,
        cardNumber : String,
        cvv : String,
        cardName : String,
        expiry : String,
        nickName : String?,
        isSaveInstrumentCheckboxClicked : Boolean,
        isSICheckboxClicked : Boolean?,
        surcharges : List<String>?
    ) : ApiResponse<PaymentMethodPostResponse>

    suspend fun emiPostRequest(
        cardNumber: String,
        expiryDate: String,
        cvv: String,
        holderName: String,
        cardType: String?,
        offerCode: String?,
        duration: Int?,
        provider : String?,
        surcharges : List<String>?
    ): ApiResponse<PaymentMethodPostResponse>

    suspend fun fetchCardDetails(
        cardNumber : String
    ) : ApiResponse<FetchCardDetails>

    suspend fun deleteSavedAddress(
        addressRef : String
    ) : ApiResponse<FetchSavedAddress>

    suspend fun methodsPostRequest(
        instrumentDetails : String,
        token : String,
        paymentType : String,
        surcharges : List<String>?
    ) : ApiResponse<PaymentMethodPostResponse>

    suspend fun fetchPaymentMethods(
        amount: Double?,
        offerId: String?
    ) : ApiResponse<List<PaymentMethod>>

    suspend fun fetchStatus() : ApiResponse<FetchStatusResponse>

    /** Remaining payment attempts per payment method (`retry-policy/remaining`). */
    suspend fun getRemainingAttempts() : ApiResponse<List<RemainingAttempt>>

    suspend fun upiIntentPostRequest(
        type: String,
        upiApp : String,
        surcharges : List<String>?
    ) : ApiResponse<PaymentMethodPostResponse>

    suspend fun upiCollectPostRequest(
        type : String,
        instrumentRef : String?,
        shopperVpa : String?,
        saveInstrument : Boolean,
        surcharges : List<String>?
    ) : ApiResponse<PaymentMethodPostResponse>

    suspend fun upiQrPostRequest(
        type : String,
        surcharges : List<String>?
    ) : ApiResponse<PaymentMethodPostResponse>

    suspend fun savedCardPostRequest(
        instrumentRef: String,
        isSICheckboxClicked: Boolean?,
        isPaidUsingSwipeToPay: Boolean = false,
        surcharges: List<String>? = null
    ) : ApiResponse<PaymentMethodPostResponse>

    suspend fun getRecommendedInstruments() : ApiResponse<List<RecommendedInstrumentsResponse>>

    suspend fun getSurcharge(
        amount : Double,
        currencyCode : String
    ) : ApiResponse<FetchSurchargeResponse>

    suspend fun getSavedAddress() : ApiResponse<List<FetchSavedAddress>>

    suspend fun deleteSavedCard(id : String, type : String) : ApiResponse<List<RecommendedInstrumentsResponse>>

    suspend fun getOffer(minAmount : Double, maxAmount : Double) : ApiResponse<List<InstantOfferResponse>>

    suspend fun applyOffer(
        offerId : List<String>,
        minAmount: Double
    ) : ApiResponse<AppliedOfferResponse>

    suspend fun autoRetryInitiatePayment(
        transactionId : String
    ) : ApiResponse<PaymentMethodPostResponse>

    /** Starts the server-side auto-refund timer for a transaction that is still PENDING. */
    suspend fun startAutoRefundTimer(
        transactionId : String
    ) : ApiResponse<AutoRefundTimerResponse>

    suspend fun submitNativeOtp(
        otp : String,
        transactionId : String,
        isTestEnv : Boolean
    ) : ApiResponse<NativeOtpResponse>

    suspend fun resendOtp(
        transactionId : String,
        isTestEnv : Boolean
    ) : ApiResponse<NativeOtpResponse>

    suspend fun nativeOtpExpired(
        transactionId: String
    ) : ApiResponse<PaymentMethodPostResponse>

    suspend fun cancelTransaction(
        transactionId : String
    ) : ApiResponse<PaymentMethodPostResponse>

    suspend fun editSavedCard(
        newNickName: String,
        instrumentRef : String
    ) : ApiResponse<RecommendedInstrumentsResponse>

}