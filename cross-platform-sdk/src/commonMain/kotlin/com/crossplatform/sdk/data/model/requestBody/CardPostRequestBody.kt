package com.crossplatform.sdk.data.model.requestBody

import com.crossplatform.sdk.data.model.BrowserData
import com.crossplatform.sdk.data.model.DeliveryAddress
import com.crossplatform.sdk.data.model.DeviceDetails
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
internal data class CardPostRequestBody(
    @SerialName("browserData") val browserData: BrowserData,
    @SerialName("instrumentDetails") val instrumentDetails: InstrumentDetails,
    @SerialName("shopper") val shopper: ShopperRequest,
    @SerialName("deviceDetails") val deviceDetails: DeviceDetails,
    @SerialName("oneTimePayment") val oneTimePayment: Boolean? = null,  // conditional field
    @SerialName("surcharges") val surcharges : List<String>? = null
) {
    @Serializable
    internal data class InstrumentDetails(
        @SerialName("type") val type: String,
        @SerialName("card") val card: CardDetails,
        @SerialName("saveInstrument") val saveInstrument: Boolean? = null  // conditional field
    )

    @Serializable
    internal data class CardDetails(
        @SerialName("number") val number: String,
        @SerialName("expiry") val expiry: String,
        @SerialName("cvc") val cvc: String,
        @SerialName("holderName") val holderName: String,
        @SerialName("nickName") val nickName: String? = null  // conditional field
    )
}


@Serializable
internal data class SavedCardPostRequestBody(
    @SerialName("browserData") val browserData: BrowserData,
    @SerialName("instrumentDetails") val instrumentDetails: Instrument,
    @SerialName("shopper") val shopper: ShopperRequest,
    @SerialName("deviceDetails") val deviceDetails: DeviceDetails,
    @SerialName("oneTimePayment") val oneTimePayment: Boolean? = null,  // conditional field
    @SerialName("swipeToPay") val swipeToPay: Boolean? = null,
    @SerialName("surcharges") val surcharges: List<String>? = null
) {
    @Serializable
    internal data class Instrument(
        @SerialName("type") val type : String, // 'card/token'
        @SerialName("savedCard") val card : SavedCard
    )

    @Serializable
    internal data class SavedCard(
        @SerialName("instrumentRef") val instrumentRef: String
    )
}

@Serializable
internal data class ShopperRequest(
    @SerialName("firstName") val firstName: String? = null,
    @SerialName("lastName") val lastName: String? = null,
    @SerialName("phoneNumber") val phoneNumber: String? = null,
    @SerialName("email") val email: String? = null,
    @SerialName("uniqueReference") val uniqueReference: String,
    @SerialName("deliveryAddress") val deliveryAddress: DeliveryAddress? = null,
    @SerialName("dateOfBirth") val dateOfBirth: String? = null,
    @SerialName("panNumber") val panNumber: String? = null,
    @SerialName("cpfNumber") val cpfNumber: String? = null,  // PIX only, "000.000.000-00"
    @SerialName("customFields") val customFields : List<CustomFieldsRequest>
)

@Serializable
internal data class CustomFieldsRequest(
    @SerialName("fieldName") val fieldName : String,
    @SerialName("fieldValue") val fieldValue : String
)