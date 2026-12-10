package com.crossplatform.sdk.data.implementation

import com.crossplatform.sdk.data.ApiResponse
import com.crossplatform.sdk.data.ServiceRequest
import com.crossplatform.sdk.data.executeWithResponse
import com.crossplatform.sdk.data.handler.CheckoutDetailsHandler
import com.crossplatform.sdk.data.handler.UserDataHandler
import com.crossplatform.sdk.data.model.AnalyticsResponse
import com.crossplatform.sdk.data.model.AppliedOfferResponse
import com.crossplatform.sdk.data.model.AutoRefundTimerResponse
import com.crossplatform.sdk.data.model.Details
import com.crossplatform.sdk.data.model.FetchCardDetails
import com.crossplatform.sdk.data.model.FetchSavedAddress
import com.crossplatform.sdk.data.model.FetchStatusResponse
import com.crossplatform.sdk.data.model.FetchSurchargeResponse
import com.crossplatform.sdk.data.model.InstantOfferResponse
import com.crossplatform.sdk.data.model.MethodInstrumentDetails
import com.crossplatform.sdk.data.model.MethodsPostRequest
import com.crossplatform.sdk.data.model.NativeOtpResponse
import com.crossplatform.sdk.data.model.PaymentMethod
import com.crossplatform.sdk.data.model.PaymentMethodPostResponse
import com.crossplatform.sdk.data.model.RemainingAttempt
import com.crossplatform.sdk.data.model.RecommendedInstrumentsResponse
import com.crossplatform.sdk.data.model.SessionDetails
import com.crossplatform.sdk.data.model.UserDetails
import com.crossplatform.sdk.data.model.requestBody.AnalyticsRequest
import com.crossplatform.sdk.data.model.requestBody.ApplyOfferRequestBody
import com.crossplatform.sdk.data.model.requestBody.CardPostRequestBody
import com.crossplatform.sdk.data.model.requestBody.DeleteSavedCardRequestBody
import com.crossplatform.sdk.data.model.requestBody.EditSavedCardRequestBody
import com.crossplatform.sdk.data.model.requestBody.EmiPostRequestBody
import com.crossplatform.sdk.data.model.requestBody.InstantOfferRequestBody
import com.crossplatform.sdk.data.model.requestBody.NativeOtpRequestBody
import com.crossplatform.sdk.data.model.requestBody.SavedCardPostRequestBody
import com.crossplatform.sdk.data.model.requestBody.SurchargeRequestBody
import com.crossplatform.sdk.data.model.requestBody.UPICollectRequestBody
import com.crossplatform.sdk.data.model.requestBody.UPIIntentRequestBody
import com.crossplatform.sdk.data.model.requestBody.UPIQRRequestBody
import com.crossplatform.sdk.data.service.ApiService
import com.crossplatform.sdk.presentation.getBrowserData
import com.crossplatform.sdk.presentation.getDeviceDetails
import com.crossplatform.sdk.presentation.getEndpoint
import com.crossplatform.sdk.presentation.getShopperDetails
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType

internal class ApiServiceImpl : ApiService {

    private val client get() = ServiceRequest.buildClient()
    private val plainClient get() = ServiceRequest.buildPlainClient()

    private val userData : UserDetails
        get() = UserDataHandler.userData

    override suspend fun getSessionDetails(): ApiResponse<SessionDetails> {
        return executeWithResponse {
            client.get("")
        }
    }

    override suspend fun callUiAnalytics(
        uiEvent: String,
        screenName: String,
        message: String
    ): ApiResponse<AnalyticsResponse> {
        val token = CheckoutDetailsHandler.tokenFlow.value
        val isTestEnv = CheckoutDetailsHandler.isTestEnvFlow.value
        val requestBody = AnalyticsRequest(
            browserData = getBrowserData(),
            callerToken = token,
            uiEvent = uiEvent,
            eventAttrs = AnalyticsRequest.EventAttrs(
                errorMessage = message,
                screenName = screenName
            ),
            deviceDetails = getDeviceDetails()
        )
        return executeWithResponse {
            plainClient.post(
                urlString = "${getEndpoint(isTestEnv)}/ui-analytics",
            ) {
                contentType(ContentType.Application.Json)
                setBody(requestBody)
            }
        }
    }

    override suspend fun cardPostRequest(
        type: String,
        cardNumber: String,
        cvv: String,
        cardName: String,
        expiry: String,
        nickName: String?,
        isSaveInstrumentCheckboxClicked: Boolean,
        isSICheckboxClicked: Boolean?,
        surcharges : List<String>?
    ): ApiResponse<PaymentMethodPostResponse> {
        val requestBody = CardPostRequestBody(
            browserData = getBrowserData(),
            instrumentDetails = CardPostRequestBody.InstrumentDetails(
                type = type,
                card = CardPostRequestBody.CardDetails(
                    number = cardNumber,
                    expiry = expiry,
                    cvc = cvv,
                    holderName = cardName,
                    nickName = nickName
                ),
                saveInstrument = isSaveInstrumentCheckboxClicked
            ),
            shopper = getShopperDetails(),
            deviceDetails = getDeviceDetails(),
            oneTimePayment = isSICheckboxClicked,
            surcharges = surcharges
        )
        return executeWithResponse {
            client.post(urlString = "") {
                contentType(ContentType.Application.Json)
                setBody(requestBody)
            }
        }
    }

    override suspend fun emiPostRequest(
        cardNumber: String,
        expiryDate: String,
        cvv: String,
        holderName: String,
        cardType: String?,
        offerCode: String?,
        duration: Int?,
        provider : String?,
        surcharges: List<String>?
    ): ApiResponse<PaymentMethodPostResponse> {
        val instrumentType = when {
            cardType == null              -> "emi/cardless"
            cardType.contains("Credit")   -> "emi/cc"
            else                          -> "emi/dc"
        }

        val instrumentDetails = if (cardType != null) {
            EmiPostRequestBody.InstrumentDetails(
                type = instrumentType,
                card = CardPostRequestBody.CardDetails(
                    number = cardNumber.replace(" ", ""),
                    expiry = expiryDate,
                    cvc = cvv,
                    holderName = holderName
                ),
                emi = EmiPostRequestBody.Emi(duration = duration),
            )
        } else {
            EmiPostRequestBody.InstrumentDetails(
                type = "emi/cardless",
                emi = EmiPostRequestBody.Emi(provider = provider)
            )
        }

        val requestBody = EmiPostRequestBody(
            browserData = getBrowserData(),
            instrumentDetails = instrumentDetails,
            offers = offerCode?.takeIf { it.trim().isNotEmpty() }?.let { listOf(it) },
            shopper = getShopperDetails(),
            deviceDetails = getDeviceDetails(),
            surcharges = surcharges
        )

        return executeWithResponse {
            client.post(urlString = "") {
                contentType(ContentType.Application.Json)
                setBody(requestBody)
            }
        }
    }

    override suspend fun fetchCardDetails(cardNumber: String): ApiResponse<FetchCardDetails> {
        return executeWithResponse {
            client.post(urlString = "bank-identification-numbers/${cardNumber}")
        }
    }

    override suspend fun deleteSavedAddress(addressRef: String): ApiResponse<FetchSavedAddress> {
        return executeWithResponse {
            client.delete(urlString = "shoppers/${userData.uniqueId}/addresses/${addressRef}")
        }
    }

    override suspend fun methodsPostRequest(
        instrumentDetails: String,
        token : String,
        paymentType : String,
        surcharges: List<String>?
    ): ApiResponse<PaymentMethodPostResponse> {
        val requestBody = MethodsPostRequest(
            browserData = getBrowserData(),
            instrumentDetails = MethodInstrumentDetails(
                type = instrumentDetails,
                paymentType = paymentType,
                details = Details(token = token)
            ),
            shopper = getShopperDetails(),
            deviceDetails = getDeviceDetails(),
            surcharges = surcharges
        )
        return executeWithResponse {
            client.post(urlString = "") {
                contentType(ContentType.Application.Json)
                setBody(requestBody)
            }
        }
    }

    override suspend fun fetchPaymentMethods(
        amount: Double?,
        offerId: String?
    ): ApiResponse<List<PaymentMethod>> {
        return executeWithResponse {
            client.get(urlString = "payment-methods") {
                url {
                    amount?.let { parameters.append("amount", "$it") }
                    offerId?.let { parameters.append("offerId", it) }
                }
            }
        }
    }

    override suspend fun fetchStatus(): ApiResponse<FetchStatusResponse> {
        val (_,transactionId) = CheckoutDetailsHandler.transactionFlow.value
        return executeWithResponse {
            client.get(urlString = "transactions/$transactionId/status")
        }
    }

    override suspend fun getRemainingAttempts(): ApiResponse<List<RemainingAttempt>> {
        return executeWithResponse {
            client.get(urlString = "retry-policy/remaining")
        }
    }

    override suspend fun upiIntentPostRequest(type: String,upiApp: String, surcharges: List<String>?): ApiResponse<PaymentMethodPostResponse> {
        val requestBody = UPIIntentRequestBody(
            browserData = getBrowserData(),
            shopper = getShopperDetails(),
            deviceDetails = getDeviceDetails(),
            instrumentDetails = UPIIntentRequestBody.Instrument(
                type = type,
                upiAppDetails = if (upiApp.isNotBlank()) {
                    UPIIntentRequestBody.UPIAppDetails(upiApp = upiApp)
                } else null
            ),
            surcharges = surcharges
        )
        return executeWithResponse {
            client.post(urlString = "") {
                contentType(ContentType.Application.Json)
                setBody(requestBody)
            }
        }
    }

    override suspend fun upiCollectPostRequest(
        type: String,
        instrumentRef: String?,
        shopperVpa: String?,
        saveInstrument : Boolean,
        surcharges: List<String>?
    ): ApiResponse<PaymentMethodPostResponse> {
        val requestBody = UPICollectRequestBody(
            browserData = getBrowserData(),
            shopper = getShopperDetails(),
            deviceDetails = getDeviceDetails(),
            instrumentDetails = UPICollectRequestBody.Instrument(
                type = type,
                upi = UPICollectRequestBody.UPIDetails(
                    instrumentRef = instrumentRef,
                    shopperVpa = shopperVpa
                ),
                saveInstrument = saveInstrument
            ),
            surcharges = surcharges
        )
        return executeWithResponse {
            client.post(urlString = "") {
                contentType(ContentType.Application.Json)
                setBody(requestBody)
            }
        }
    }

    override suspend fun upiQrPostRequest(
        type : String,
        surcharges: List<String>?
    ): ApiResponse<PaymentMethodPostResponse> {
        val requestBody = UPIQRRequestBody(
            browserData = getBrowserData(),
            shopper = getShopperDetails(),
            deviceDetails = getDeviceDetails(),
            instrumentDetails = UPIQRRequestBody.Instrument(
                type = type
            ),
            surcharges = surcharges
        )
        return executeWithResponse {
            client.post(urlString = "") {
                contentType(ContentType.Application.Json)
                setBody(requestBody)
            }
        }
    }

    override suspend fun savedCardPostRequest(instrumentRef: String, isSICheckboxClicked: Boolean?, isPaidUsingSwipeToPay: Boolean, surcharges: List<String>?): ApiResponse<PaymentMethodPostResponse> {
        val requestBody = SavedCardPostRequestBody(
            browserData = getBrowserData(),
            shopper = getShopperDetails(),
            deviceDetails = getDeviceDetails(),
            instrumentDetails = SavedCardPostRequestBody.Instrument(
                type = "card/token",
                card = SavedCardPostRequestBody.SavedCard(
                    instrumentRef = instrumentRef
                )
            ),
            oneTimePayment = isSICheckboxClicked == false,
            swipeToPay = isPaidUsingSwipeToPay,
            surcharges = surcharges
        )
        return executeWithResponse {
            client.post(urlString = "") {
                contentType(ContentType.Application.Json)
                setBody(requestBody)
            }
        }
    }

    override suspend fun getRecommendedInstruments(): ApiResponse<List<RecommendedInstrumentsResponse>> {
        return executeWithResponse {
            client.get(urlString = "shoppers/${userData.uniqueId}/recommended-instruments") {
                contentType(ContentType.Application.Json)
            }
        }
    }

    override suspend fun getSurcharge(
        amount: Double,
        currencyCode: String
    ): ApiResponse<FetchSurchargeResponse> {
        val requestBody = SurchargeRequestBody(
            discountedMoney = SurchargeRequestBody.DiscountedMoney(
                amount = amount,
                currencyCode = currencyCode
            )
        )
        return executeWithResponse {
            client.post(urlString = "surcharges/evaluate") {
                contentType(ContentType.Application.Json)
                setBody(requestBody)
            }
        }
    }

    override suspend fun getSavedAddress(): ApiResponse<List<FetchSavedAddress>> {
        return executeWithResponse {
            client.get(urlString = "shoppers/${userData.uniqueId}/addresses")
        }
    }

    override suspend fun deleteSavedCard(id: String, type : String): ApiResponse<List<RecommendedInstrumentsResponse>> {
        val requestBody = DeleteSavedCardRequestBody(
            type = type,
            instrumentRef = id
        )
        return executeWithResponse {
            client.delete(urlString = "shoppers/${userData.uniqueId}/instruments/$id") {
                contentType(ContentType.Application.Json)
                setBody(requestBody)
            }
        }
    }

    override suspend fun getOffer(
        minAmount: Double,
        maxAmount: Double
    ): ApiResponse<List<InstantOfferResponse>> {
        val (_, currencyCode) = CheckoutDetailsHandler.currencyFlow.value
        val requestBody = InstantOfferRequestBody(
            minAmount = minAmount,
            maxAmount = maxAmount,
            currencyCode = currencyCode
        )
        return executeWithResponse{
            client.post(urlString = "offers/search") {
                contentType(ContentType.Application.Json)
                setBody(requestBody)
            }
        }
    }

    override suspend fun applyOffer(
        offerId: List<String>,
        minAmount: Double
    ): ApiResponse<AppliedOfferResponse> {
        val requestBody = ApplyOfferRequestBody(
            offerSearchRequest = ApplyOfferRequestBody.OfferSearchRequest(
                minAmount = minAmount,
                offers = offerId
            ),
        )
        return executeWithResponse{
            client.post(urlString = "offers/evaluate") {
                contentType(ContentType.Application.Json)
                setBody(requestBody)
            }
        }
    }

    override suspend fun autoRetryInitiatePayment(
        transactionId : String
    ): ApiResponse<PaymentMethodPostResponse> {
        return executeWithResponse{
            client.post(urlString = "transactions/${transactionId}/clones") {
                contentType(ContentType.Application.Json)
            }
        }
    }

    override suspend fun startAutoRefundTimer(
        transactionId : String
    ): ApiResponse<AutoRefundTimerResponse> {
        return executeWithResponse {
            client.post(urlString = "transactions/$transactionId/auto-refund-timer") {
                contentType(ContentType.Application.Json)
            }
        }
    }

    override suspend fun submitNativeOtp(otp: String, transactionId : String, isTestEnv : Boolean): ApiResponse<NativeOtpResponse> {
        val requestBody = NativeOtpRequestBody(
            otpValue = otp
        )
        return executeWithResponse {
            plainClient.post(
                urlString = "${getEndpoint(isTestEnv)}/transactions/${transactionId}/native-otps/submit"
            ) {
                contentType(ContentType.Application.Json)
                setBody(requestBody)
            }
        }
    }

    override suspend fun resendOtp(transactionId : String,isTestEnv : Boolean): ApiResponse<NativeOtpResponse> {
        return executeWithResponse {
            plainClient.post(
                urlString = "${getEndpoint(isTestEnv)}/transactions/${transactionId}/native-otps/resend"
            ) {
                contentType(ContentType.Application.Json)
            }
        }
    }

    override suspend fun nativeOtpExpired(
        transactionId: String
    ): ApiResponse<PaymentMethodPostResponse> {
        return executeWithResponse {
            client.post(
                urlString = "transactions/${transactionId}/expire"
            ) {
                contentType(ContentType.Application.Json)
            }
        }
    }

    override suspend fun cancelTransaction(transactionId: String): ApiResponse<PaymentMethodPostResponse> {
        return executeWithResponse{
            client.post(urlString = "transactions/${transactionId}/cancel") {
                contentType(ContentType.Application.Json)
            }
        }
    }

    override suspend fun editSavedCard(
        newNickName: String,
        instrumentRef: String
    ): ApiResponse<RecommendedInstrumentsResponse> {
        val requestBody = EditSavedCardRequestBody(
            type = "Card",
            cardNickName = newNickName
        )
        return executeWithResponse{
            client.put(urlString = "shoppers/${userData.uniqueId}/instruments/${instrumentRef}") {
                contentType(ContentType.Application.Json)
                setBody(requestBody)
            }
        }
    }
}