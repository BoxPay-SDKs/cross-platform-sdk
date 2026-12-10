package com.crossplatform.sdk.domain.repo

import com.crossplatform.sdk.data.ApiResponse
import com.crossplatform.sdk.data.model.FetchSurchargeResponse
import com.crossplatform.sdk.data.model.PaymentMethodPostResponse
import com.crossplatform.sdk.data.model.RecommendedInstrumentsResponse
import com.crossplatform.sdk.data.model.RemainingAttempt
import com.crossplatform.sdk.data.model.SessionDetails

internal interface MainScreenRepo {
    suspend fun getSessionDetails() : ApiResponse<SessionDetails>

    suspend fun getRemainingAttempts() : ApiResponse<List<RemainingAttempt>>

    suspend fun postUpiIntentRequest(
        type : String,
        upiApp : String,
        surcharges : List<String>?
    ) : ApiResponse<PaymentMethodPostResponse>

    suspend fun postUpiCollectRequest(
        type : String,
        instrumentRef : String?,
        shopperVpa : String?,
        saveInstrument : Boolean,
        surcharges : List<String>?
    ) : ApiResponse<PaymentMethodPostResponse>

    suspend fun fetchRecommendedInstruments() : ApiResponse<List<RecommendedInstrumentsResponse>>

    suspend fun postSavedCardRequest(instrumentRef : String, isSICheckboxChecked : Boolean, isPaidUsingSwipeToPay: Boolean = false, surcharges: List<String>? = null) : ApiResponse<PaymentMethodPostResponse>

    suspend fun getSurcharge(amount : Double, currencyCode : String) : ApiResponse<FetchSurchargeResponse>

    suspend fun deleteSavedCard(id : String, type : String) : ApiResponse<List<RecommendedInstrumentsResponse>>

    suspend fun postUPIQrRequest(type : String, surcharges : List<String>?) : ApiResponse<PaymentMethodPostResponse>

    suspend fun editSavedCard(newNickName : String, instrumentRef : String) : ApiResponse<RecommendedInstrumentsResponse>
}