package com.crossplatform.sdk.presentation.screens

import com.crossplatform.sdk.presentation.applePayConfig
import com.crossplatform.sdk.presentation.googlePayConfig
import crossplatformsdk.cross_platform_sdk.generated.resources.ic_timer
import crossplatformsdk.cross_platform_sdk.generated.resources.recently_used_title
import com.crossplatform.sdk.presentation.methodSurchargeFee
import com.crossplatform.sdk.presentation.payableAmount
import com.crossplatform.sdk.presentation.isTabletDevice
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.crossplatform.sdk.data.handler.CheckoutDetailsHandler
import com.crossplatform.sdk.data.handler.UserDataHandler
import com.crossplatform.sdk.data.model.AnalyticsEvents
import com.crossplatform.sdk.domain.handler.AffirmCheckoutItem
import com.crossplatform.sdk.domain.handler.AffirmExpressCheckoutConfig
import com.crossplatform.sdk.domain.handler.ApplePayExpressCheckoutConfig
import com.crossplatform.sdk.domain.handler.ExpressCheckoutPaymentRequest
import com.crossplatform.sdk.domain.handler.ExpressCheckoutPaymentResult
import com.crossplatform.sdk.domain.handler.GooglePayExpressCheckoutConfig
import com.crossplatform.sdk.domain.handler.RevolutPayExpressCheckoutConfig
import com.crossplatform.sdk.domain.handler.handleApplePayResult
import com.crossplatform.sdk.domain.model.TransactionStatusEnum
import com.crossplatform.sdk.domain.model.isPixInstrument
import com.crossplatform.sdk.presentation.SectionTitle
import com.crossplatform.sdk.presentation.UiState
import com.crossplatform.sdk.presentation.buildAddressString
import com.crossplatform.sdk.presentation.components.AddressComponent
import com.crossplatform.sdk.presentation.components.EditCardNickNameContent
import com.crossplatform.sdk.presentation.components.ExpressCheckout
import com.crossplatform.sdk.presentation.components.Footer
import com.crossplatform.sdk.presentation.components.BlockedMethodWrapper
import com.crossplatform.sdk.presentation.components.MorePaymentMethods
import com.crossplatform.sdk.presentation.components.OfferSection
import com.crossplatform.sdk.presentation.components.OrderDetails
import com.crossplatform.sdk.presentation.components.PaymentSelectorView
import com.crossplatform.sdk.presentation.components.SavedCardComponent
import com.crossplatform.sdk.presentation.components.ShimmerView
import com.crossplatform.sdk.presentation.components.ShowLoadingComponent
import com.crossplatform.sdk.presentation.components.ShowUpdateAmountBottomSheet
import com.crossplatform.sdk.presentation.components.UPIComponent
import com.crossplatform.sdk.presentation.getAffirmAddress
import com.crossplatform.sdk.presentation.buildGooglePayLineItems
import com.crossplatform.sdk.presentation.components.NativeOTPBottomSheet
import com.crossplatform.sdk.presentation.isPresentInSurchargeModel
import com.crossplatform.sdk.presentation.qrMethodSurcharges
import com.crossplatform.sdk.presentation.surchargesFor
import com.crossplatform.sdk.presentation.amountWithoutExpressSurcharge
import com.crossplatform.sdk.presentation.canRecalculateAmount
import com.crossplatform.sdk.presentation.withoutBrands
import com.crossplatform.sdk.domain.handler.ExpressCheckoutLineItem
import com.crossplatform.sdk.presentation.launchUpiIntent
import com.crossplatform.sdk.presentation.rememberExpressCheckoutPaymentHandler
import com.crossplatform.sdk.presentation.theme.LocalSDKFonts
import com.crossplatform.sdk.presentation.toComposeColor
import com.crossplatform.sdk.presentation.viewmodel.MainScreenViewModel
import crossplatformsdk.cross_platform_sdk.generated.resources.Res
import crossplatformsdk.cross_platform_sdk.generated.resources.apple_pay_unavailable_desc
import crossplatformsdk.cross_platform_sdk.generated.resources.apple_pay_unavailable_header
import crossplatformsdk.cross_platform_sdk.generated.resources.cancel_cta
import crossplatformsdk.cross_platform_sdk.generated.resources.confirm_to_delete_card_header
import crossplatformsdk.cross_platform_sdk.generated.resources.credit_and_debit_card_title
import crossplatformsdk.cross_platform_sdk.generated.resources.express_checkout_title
import crossplatformsdk.cross_platform_sdk.generated.resources.ic_upi
import crossplatformsdk.cross_platform_sdk.generated.resources.more_payment_options_title
import crossplatformsdk.cross_platform_sdk.generated.resources.no_cta
import crossplatformsdk.cross_platform_sdk.generated.resources.sub_total_info
import crossplatformsdk.cross_platform_sdk.generated.resources.offers_and_discount_title
import crossplatformsdk.cross_platform_sdk.generated.resources.order_details_title
import crossplatformsdk.cross_platform_sdk.generated.resources.pay_by_any_upi_title
import crossplatformsdk.cross_platform_sdk.generated.resources.payment_options_title
import crossplatformsdk.cross_platform_sdk.generated.resources.recommended_title
import crossplatformsdk.cross_platform_sdk.generated.resources.unable_to_remove_card_desc
import crossplatformsdk.cross_platform_sdk.generated.resources.unable_to_remove_card_header
import crossplatformsdk.cross_platform_sdk.generated.resources.upi_info
import crossplatformsdk.cross_platform_sdk.generated.resources.upi_mandate_info
import crossplatformsdk.cross_platform_sdk.generated.resources.upi_one_time_mandate_title
import crossplatformsdk.cross_platform_sdk.generated.resources.yes_cta
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.stringResource
import com.crossplatform.sdk.presentation.theme.LocalSDKColors

@OptIn(ExperimentalResourceApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun MainScreen(
    viewModel : MainScreenViewModel,
    onProceedCardScreen: (isAutoNavigationEnabled: Boolean) -> Unit,
    onProceedEMIScreen: (isAutoNavigationEnabled: Boolean) -> Unit,
    onProceedAddressScreen: (isNewAddress : Boolean) -> Unit,
    onProceedSavedAddressScreen: () -> Unit,
    onProceedNetBankingScreen: (isAutoNavigationEnabled: Boolean) -> Unit,
    onProceedWalletScreen: (isAutoNavigationEnabled: Boolean) -> Unit,
    onProceedBNPLScreen: (isAutoNavigationEnabled: Boolean) -> Unit,
    onProceedUPITimerScreen: (shopperVpa: String) -> Unit,
    onShowSwipeToPay : () -> Unit,
    onProceedInstantOfferScreen : () -> Unit,
    selectedOfferCode: String,
    onSetSelectedOfferCode : (String) -> Unit,
    onProceedPayNowScreen : (String) -> Unit,
    onProceedPixScreen : (instrumentType: String) -> Unit = {}
) {
    val screenState by viewModel.state.collectAsStateWithLifecycle()
    val blockedMethods by viewModel.blockedMethods.collectAsStateWithLifecycle()
    val boxPayAnimationVisible by viewModel.isBoxPayAnimationLoading.collectAsStateWithLifecycle()
    val showWebView by viewModel.showWebViewScreen.collectAsStateWithLifecycle()
    val shopperFlow = CheckoutDetailsHandler.shopperFieldsConfigFlow.collectAsStateWithLifecycle()
    val firstName = UserDataHandler.firstNameFlow.collectAsStateWithLifecycle()
    val lastName = UserDataHandler.lastNameFlow.collectAsStateWithLifecycle()
    val email = UserDataHandler.emailFlow.collectAsStateWithLifecycle()
    val completePhoneNumber = UserDataHandler.completePhoneNumberFlow.collectAsStateWithLifecycle()
    val addressFlow = UserDataHandler.addressFlow.collectAsStateWithLifecycle()
    val labelFlow = UserDataHandler.labelFlow.collectAsStateWithLifecycle()
    val customFieldsFlow = UserDataHandler.customFieldsFlow.collectAsStateWithLifecycle()

    val focusedTextInputBorderColor = CheckoutDetailsHandler.focusedBorderColorFlow.collectAsStateWithLifecycle()
    val unfocusedTextInputBorderColor = CheckoutDetailsHandler.unfocusedBorderColorFlow.collectAsStateWithLifecycle()
    val buttonTextColor = CheckoutDetailsHandler.buttonTextColorFlow.collectAsStateWithLifecycle()
    val buttonColor = CheckoutDetailsHandler.buttonColorFlow.collectAsStateWithLifecycle()
    val currencyFlow = CheckoutDetailsHandler.currencyFlow.collectAsStateWithLifecycle()
    val (_, currencyCode) = currencyFlow.value
    val amount = CheckoutDetailsHandler.amountFlow.collectAsStateWithLifecycle()
    val amountBeforeSurcharge = CheckoutDetailsHandler.amountBeforeSurchargeFlow.collectAsStateWithLifecycle()
    val ctaBorderRadius = CheckoutDetailsHandler.ctaBorderRadiusFlow.collectAsStateWithLifecycle()
    val shopperToken = CheckoutDetailsHandler.shopperTokenFlow.collectAsStateWithLifecycle()
    val discountAmount = CheckoutDetailsHandler.discountAmountFlow.collectAsStateWithLifecycle()
    val surchargeDetails = CheckoutDetailsHandler.surchargeDetailsFlow.collectAsStateWithLifecycle()
    val isSICheckboxChecked = CheckoutDetailsHandler.isSICheckboxCheckedFlow.collectAsStateWithLifecycle()
    val isSICheckboxEnabled = CheckoutDetailsHandler.isSICheckboxEnabledFlow.collectAsStateWithLifecycle()
    val isOrderItemDetailsVisible = CheckoutDetailsHandler.isOrderItemDetailsVisibleFlow.collectAsStateWithLifecycle()
    val showQROnLoad = CheckoutDetailsHandler.showQROnLoadFlow.collectAsStateWithLifecycle()
    val isTestEnv = CheckoutDetailsHandler.isTestEnvFlow.collectAsStateWithLifecycle()
    val errorMessage = CheckoutDetailsHandler.errorMessageFlow.collectAsStateWithLifecycle()
    val merchantNameFlow = CheckoutDetailsHandler.merchantNameFlow.collectAsStateWithLifecycle()

    val paymentHandler = rememberExpressCheckoutPaymentHandler(isTestEnv.value)
    var googleConfig : GooglePayExpressCheckoutConfig? = null
    var revolutPay : RevolutPayExpressCheckoutConfig? = null
    var affirmCheckout : AffirmExpressCheckoutConfig? = null
    var expressCheckoutPaymentRequest : ExpressCheckoutPaymentRequest? = null
    var applePayConfig : ApplePayExpressCheckoutConfig? = null
    // Instrument type of the additional method (PayNow, PIX) that was tapped
    val additionalMethodsInstrumentRef = remember {
        mutableStateOf("")
    }

    val selectedDeleteCardId = remember {
        mutableStateOf("")
    }
    val isShowSavedCardDeleteConfirmation = remember {
        mutableStateOf(false)
    }
    val selectedDeleteCardName = remember {
        mutableStateOf("")
    }
    val showUpdatedAmountBottomSheet = remember {
        mutableStateOf(false)
    }

    val selectedMethod = remember {
        mutableStateOf("")
    }
    val isToastVisible by viewModel.isToastVisible.collectAsStateWithLifecycle()

    val selectedRecommendedInstrumentId = viewModel.selectedRecommendedInstrumentId
    val selectedSavedCardId = remember {
        mutableStateOf("")
    }

    val selectedUpiInstrumentId = remember {
        mutableStateOf("")
    }
    val openSectionState = viewModel.openSection

    val selectedPaymentNetwork = remember {
        mutableStateOf("")
    }

    val expressCheckoutCountryCode = remember {
        mutableStateOf("IN")
    }

    val isShowEditNicknameSheet = remember { mutableStateOf(false) }
    val editCardId = remember { mutableStateOf("") }
    val editCardNickName = remember { mutableStateOf("") }
    val editCardDisplayValue = remember { mutableStateOf("") }
    val isSavingNickName = remember { mutableStateOf(false) }
    val showNickNameSaveError = remember { mutableStateOf(false) }
    val editSavedCardSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { targetValue -> targetValue != SheetValue.Hidden }
    )
    val showCancelModal = remember {
        mutableStateOf(false)
    }
    val isApplePayUnavailable = remember {
        mutableStateOf(false)
    }

    // Affirm surcharges come in as buynowpaylater, optionally limited to the Affirm network
    fun affirmSurcharges() = surchargesFor(surchargeDetails.value, "buynowpaylater", "Affirm", true)
        .filter { it.applicableOn.isNotBlank() }

    fun startAffirm(total: Double, amountToRestore: Double, surchargeList: List<String>?) {
        val config = affirmCheckout ?: return
        viewModel.isBoxPayAnimationLoading.value = true
        CheckoutDetailsHandler.setAmount(total)
        paymentHandler.launchAffirm(
            request = ExpressCheckoutPaymentRequest(
                amount = total,
                currencyCode = currencyCode,
                countryCode = expressCheckoutCountryCode.value
            ),
            config = config,
            isSandbox = isTestEnv.value,
            onResult = { result ->
                when (result) {
                    is ExpressCheckoutPaymentResult.Cancelled, is ExpressCheckoutPaymentResult.Failure -> {
                        CheckoutDetailsHandler.setAmount(amountToRestore)
                        viewModel.isBoxPayAnimationLoading.value = false
                    }
                    is ExpressCheckoutPaymentResult.Success -> {
                        viewModel.onProceedAffirm(result.checkoutToken ?: "", surchargeList)
                    }
                }
            }
        )
    }

    fun startApplePay(total: Double, lineItems: List<ExpressCheckoutLineItem>) {
        val config = applePayConfig ?: return
        // Amount to restore if the shopper backs out: total minus Apple Pay / Wallet surcharges.
        val amountWithoutWalletSurcharge =
            amountWithoutExpressSurcharge(total, surchargeDetails.value, "applepay")
        val surchargeList = viewModel.resolveSurchargeList("applepay")

        viewModel.isBoxPayAnimationLoading.value = true
        paymentHandler.launchApplePay(
            request = ExpressCheckoutPaymentRequest(
                amount = total,
                currencyCode = currencyCode,
                countryCode = expressCheckoutCountryCode.value,
                lineItems = lineItems,
                totalLabel = merchantNameFlow.value.ifBlank { "Total" }
            ),
            config = config,
            onResult = { result ->
                handleApplePayResult(
                    result = result,
                    amountToRestore = amountWithoutWalletSurcharge,
                    onPay = { token -> viewModel.onProceedApplePay(token, surchargeList) },
                    onStopLoader = { viewModel.isBoxPayAnimationLoading.value = false },
                    onUnavailable = { isApplePayUnavailable.value = true },
                    onFailed = {
                        CheckoutDetailsHandler.setStatus(TransactionStatusEnum.FAILED.name)
                        CheckoutDetailsHandler.setErrorMessage(errorMessage.value)
                        CheckoutDetailsHandler.setSessionFailed()
                    }
                )
            }
        )
    }

    when (screenState) {
        is UiState.Loading ->  ShimmerView(modifier = Modifier.fillMaxSize())
        is UiState.Error   -> {
            val message = (screenState as UiState.Error).message
            Text("Welcome to error screen $message")
            LaunchedEffect(message) {
                viewModel.callUiAnalytics(
                    event      = AnalyticsEvents.SDK_CRASH.value,
                    screenName = "Main screen",
                    message    = "mainscreen not loaded $message",
                )
            }
        }
        is UiState.Success -> {
            val response = (screenState as UiState.Success).data
            viewModel.isLoadingSession.value = false
            if(response.status == TransactionStatusEnum.EXPIRED) {
                LaunchedEffect(Unit) {
                    viewModel.callCheckoutSessionExpireModal(
                        transactionId = response.transactionId
                    )
                }
                return
            }

            if(response.status == TransactionStatusEnum.SUCCESS || response.status == TransactionStatusEnum.PROCESSING) {
                LaunchedEffect(Unit) {
                    viewModel.callCheckoutSessionSuccessModal(
                        transactionId = response.transactionId,
                        dateNTime = response.successfulTimeStamp,
                        paymentMethod = response.successfulPaymentMethod,
                        status = response.status
                    )
                }
                return
            }

            if(response.paymentsAttemptExhausted) {
                LaunchedEffect(Unit) {
                    CheckoutDetailsHandler.setIsCheckoutMaxAttemptsReached()
                }
                return
            }

            LaunchedEffect(Unit) {
                viewModel.loadBlockedMethods()
            }

            LaunchedEffect(Unit) {
                viewModel.startSessionCountdown(response.sessionExpiryTimer)
            }

            val isMandatoryCustomFieldMissing = customFieldsFlow.value.any {
                it.enabled && it.mandatory && it.fieldValue.isNullOrBlank()
            }

            val isMandatoryDataMissing =
                (shopperFlow.value.isFullNameEnabled  && shopperFlow.value.isFullNameEditable  && firstName.value.isNullOrEmpty()) ||
                        (shopperFlow.value.isEmailEnabled     && shopperFlow.value.isEmailEditable     && email.value.isNullOrEmpty()) ||
                        (shopperFlow.value.isPhoneEnabled     && shopperFlow.value.isPhoneEditable     && completePhoneNumber.value.isNullOrEmpty()) ||
                        (shopperFlow.value.isShippingAddressEnabled && shopperFlow.value.isShippingAddressEditable && addressFlow.value.address1.isNullOrEmpty()) ||
                        isMandatoryCustomFieldMissing

            if (isMandatoryDataMissing) {
                onProceedAddressScreen(true)
            }
            val showSwipeToPay = !isMandatoryDataMissing &&
                    viewModel.recommendedList.value.isNotEmpty()

            LaunchedEffect(Unit) {
                if(showSwipeToPay && !viewModel.isSwipeToPayVisible.value && !showQROnLoad.value) {
                    viewModel.isSwipeToPayVisible.value = true
                    onShowSwipeToPay()
                }
            }
            val showAddressComponent =
                shopperFlow.value.isShippingAddressEnabled ||
                        shopperFlow.value.isFullNameEnabled ||
                        shopperFlow.value.isEmailEnabled ||
                        shopperFlow.value.isPhoneEnabled

            val isAddressComponentClickable =
                shopperFlow.value.isShippingAddressEditable ||
                        shopperFlow.value.isFullNameEditable ||
                        shopperFlow.value.isEmailEditable ||
                        shopperFlow.value.isPhoneEditable

            val otherPaymentMethodEnabled =
                response.methodFlags.isCardsVisible ||
                        response.methodFlags.isWalletVisible ||
                        response.methodFlags.isNetBankingVisible ||
                        response.methodFlags.isEMIVisible ||
                        response.methodFlags.isBNPLVisible ||
                        response.methodFlags.additionalPaymentMethods.isNotEmpty()

            val isTablet = isTabletDevice()
            val amountWithoutSurcharge = amountBeforeSurcharge.value - discountAmount.value
            // Amount before any method-specific surcharge: what other screens and express checkout build on
            val baseAmount = payableAmount(amountWithoutSurcharge, surchargeDetails.value, "", "", isTablet)
            val removeMethodSurcharge = { CheckoutDetailsHandler.setAmount(baseAmount) }

            revolutPay = RevolutPayExpressCheckoutConfig(
                revolutReturnUrl = viewModel.revolutReturnUrl.value,
                orderToken = viewModel.revolutOrderToken.value,
                merchantPublicKey = response.revolutPublicKey ?: ""
            )

            affirmCheckout = AffirmExpressCheckoutConfig(
                publicKey = response.affirmPublicKey ?: "",
                merchantName = merchantNameFlow.value,
                items = response.orderDetails?.items?.takeIf { it.isNotEmpty() }?.map { item ->
                    AffirmCheckoutItem(
                        name = item.imageTitle ?: "Item",
                        sku = item.imageTitle ?: "",
                        unitPrice = item.amount ?: 0.0,
                        quantity = item.imageQty ?: 1,
                        imageUrl = item.imageUrl
                    )
                } ?: listOf(
                    AffirmCheckoutItem(
                        name = "Order total",
                        sku = "order-total",
                        unitPrice = baseAmount,
                        quantity = 1
                    )
                ),
                shippingAmount = response.orderDetails?.shippingAmount ?: 0.0,
                taxAmount = response.orderDetails?.taxAmount ?: 0.0,
                shippingAddress = getAffirmAddress(),
                orderId = response.orderId
            )

            expressCheckoutCountryCode.value = response.countryCode

            googleConfig = response.googlePayConfig()

            applePayConfig = response.applePayConfig()

            val showApplePay = paymentHandler.isApplePayAvailable()
            // Null until Google Pay has answered
            val googlePayAvailability by produceState<Boolean?>(initialValue = null, key1 = googleConfig) {
                value = paymentHandler.isGooglePayAvailable(googleConfig)
            }
            val showGooglePay = googlePayAvailability == true
            val showRevolutPay = paymentHandler.isRevolutPayAvailable()
            val showAffirm = paymentHandler.isAffirmAvailable()

            val showApplePayButton = response.methodFlags.isApplePayVisible && showApplePay
            val showGooglePayButton = response.methodFlags.isGooglePayVisible && showGooglePay
            val showRevolutPayButton = response.methodFlags.isRevolutPayVisible && showRevolutPay
            val showAffirmButton = response.methodFlags.isAffirmPayVisible && showAffirm
            val isExpressCheckoutVisible =
                showApplePayButton || showGooglePayButton || showRevolutPayButton || showAffirmButton
            // Don't open a section that would have to close again once Google Pay answers
            val isExpressCheckoutPending =
                response.methodFlags.isGooglePayVisible && googlePayAvailability == null

            // Wallets offered as express buttons are left out of the wallet lists
            val expressWalletBrands = buildSet {
                if (showApplePayButton) add("ApplePay")
                if (showGooglePayButton) add("GooglePay")
                if (showRevolutPayButton) add("RevolutPay")
            }
            SideEffect { viewModel.expressWalletBrands.value = expressWalletBrands }

            // Same for Affirm in the BNPL lists
            val expressBnplBrands = if (showAffirmButton) setOf("Affirm") else emptySet()
            SideEffect { viewModel.expressBnplBrands.value = expressBnplBrands }

            val isRecommendedVisible = viewModel.recommendedList.value.isNotEmpty() &&
                    response.methodFlags.isUPIVisible
            val defaultSection = when {
                // A QR requested on load lives inside UPI, so that has to start open
                showQROnLoad.value && isTabletDevice() && response.methodFlags.isUPIVisible -> "upi"
                // With express checkout on screen everything starts collapsed, so no method surcharge is added
                isExpressCheckoutVisible || isExpressCheckoutPending -> ""
                isRecommendedVisible -> "recommended"
                response.methodFlags.isUPIVisible -> "upi"
                response.methodFlags.isUPIOtmVisible -> "upionetimemandate"
                otherPaymentMethodEnabled &&
                        viewModel.cardsRecommendedList.value.isNotEmpty() -> "card"
                else -> ""
            }
            val openSection = (openSectionState.value ?: defaultSection)
                .takeUnless { it in blockedMethods } ?: ""

            val selectedRecommended = viewModel.recommendedList.value
                .find { it.id == selectedRecommendedInstrumentId.value }
            val selectedRecommendedType = selectedRecommended?.type?.lowercase()

            // Surcharge follows what the user can see: the open section, or the option picked in Recommended
            val surchargeMethod = when (openSection) {
                "recommended" -> selectedRecommendedType ?: ""
                else -> openSection
            }
            val isSavedUpiSelected = selectedUpiInstrumentId.value.isNotEmpty() &&
                    (openSection == "upi" || openSection == "upionetimemandate")
            val surchargeNetwork = when {
                surchargeMethod == "card" -> if (openSection == "card") {
                    viewModel.cardsRecommendedList.value
                        .find { it.id == selectedSavedCardId.value }?.brand ?: ""
                } else {
                    selectedRecommended?.brand ?: ""
                }
                isSavedUpiSelected || (openSection == "recommended" && selectedRecommendedType == "upi") -> "Collect"
                selectedPaymentNetwork.value == "QR" ->
                    if (openSection == "upionetimemandate") "UpiQrOtm" else "UpiQr"
                else -> selectedPaymentNetwork.value
            }

            // Runs even when order details are hidden, so the Pay amount always matches the codes sent
            val isSwipeSheetOpen = viewModel.isSwipeToPaySheetOpen.value
            LaunchedEffect(surchargeMethod, surchargeNetwork, surchargeDetails.value, amountWithoutSurcharge, boxPayAnimationVisible, isSwipeSheetOpen) {
                // While Swipe to Pay is open, the total belongs to the instrument in that sheet
                // Once paid, the total has to stay at what was charged: the success screen and receipt read it
                val isPaid = CheckoutDetailsHandler.checkoutDetails.isPaymentSuccessful
                if (canRecalculateAmount(boxPayAnimationVisible, isSwipeSheetOpen, isPaid)) {
                    CheckoutDetailsHandler.setAmount(
                        payableAmount(amountWithoutSurcharge, surchargeDetails.value, surchargeMethod, surchargeNetwork, isTablet)
                    )
                }
            }

            fun openOnly(section: String) {
                openSectionState.value = section
                selectedPaymentNetwork.value = ""
                selectedUpiInstrumentId.value = ""
                selectedRecommendedInstrumentId.value = ""
            }
            fun toggleSection(section: String) = openOnly(if (openSection == section) "" else section)

            val enabledMethods = buildList {
                if (response.methodFlags.isCardsVisible) add("card")
                if (response.methodFlags.isWalletVisible) add("wallet")
                if (response.methodFlags.isNetBankingVisible) add("netbanking")
                if (response.methodFlags.isEMIVisible) add("emi")
                if (response.methodFlags.isBNPLVisible) add("bnpl")
                if (response.methodFlags.isUPIVisible) add("upi")
                // Counted so that e.g. cards + PIX does not skip straight to the card screen
                if (response.methodFlags.additionalPaymentMethods.isNotEmpty()) add("additional")
            }.distinct()

            val shouldAutoNavigate =
                enabledMethods.size == 1 &&
                        !isMandatoryDataMissing &&
                        !showAddressComponent &&
                        !isOrderItemDetailsVisible.value

            LaunchedEffect(shouldAutoNavigate) {
                if (!shouldAutoNavigate) return@LaunchedEffect

                when (enabledMethods.first()) {
                    "card" -> onProceedCardScreen(true)
                    "wallet" -> onProceedWalletScreen(true)
                    "netbanking" -> onProceedNetBankingScreen(true)
                    "emi" -> onProceedEMIScreen(true)
                    "bnpl" -> onProceedBNPLScreen(true)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LocalSDKColors.current.surface)
                    .verticalScroll(rememberScrollState())
            ) {

                // --- Address ---
                if (showAddressComponent) {
                    AddressComponent(
                        address = buildAddressString(),
                        navigateToAddressScreen = {
                            viewModel.removeQRFromView()
                            if (shopperFlow.value.isShippingAddressEnabled && !shopperToken.value.isNullOrBlank())
                                onProceedSavedAddressScreen()
                            else if (isAddressComponentClickable) onProceedAddressScreen(false)
                        },
                        isEmailEditable = shopperFlow.value.isEmailEditable,
                        isPhoneEditable = shopperFlow.value.isPhoneEditable,
                        isFullNameEditable = shopperFlow.value.isFullNameEditable,
                        isShippingAddressEditable = shopperFlow.value.isShippingAddressEditable,
                        isEmailEnabled = shopperFlow.value.isEmailEnabled,
                        isPhoneEnabled = shopperFlow.value.isPhoneEnabled,
                        isFullNameEnabled = shopperFlow.value.isFullNameEnabled,
                        isShippingAddressEnabled = shopperFlow.value.isShippingAddressEnabled,
                        firstName = firstName.value,
                        lastName = lastName.value,
                        email = email.value,
                        completePhoneNumber = completePhoneNumber.value,
                        labelType = labelFlow.value.first,
                        labelName = labelFlow.value.second
                    )
                }

                if (isExpressCheckoutVisible) {
                    val subTotalLabel = stringResource(Res.string.sub_total_info)
                    SectionTitle(stringResource(Res.string.express_checkout_title))
                    ExpressCheckout(
                        onClickRevolut = {
                            if(isPresentInSurchargeModel(surchargeDetails.value, "revolutpay")) {
                                selectedMethod.value = "revolutpay"
                                showUpdatedAmountBottomSheet.value = true
                            } else{
                                viewModel.onClickRevolutPay(null)
                            }
                        },
                        onClickApplePay = {
                            if(isPresentInSurchargeModel(surchargeDetails.value, "applepay")) {
                                selectedMethod.value = "applepay"
                                showUpdatedAmountBottomSheet.value = true
                            } else {
                                startApplePay(
                                    baseAmount,
                                    buildGooglePayLineItems(surchargeDetails.value, baseAmount, subTotalLabel, "applepay")
                                )
                            }
                        },
                        onClickGooglePay = {
                            if(isPresentInSurchargeModel(surchargeDetails.value, "googlepay")) {
                                selectedMethod.value = "googlepay"
                                showUpdatedAmountBottomSheet.value = true
                            } else{
                                viewModel.isBoxPayAnimationLoading.value = true
                                expressCheckoutPaymentRequest = ExpressCheckoutPaymentRequest(
                                    amount = baseAmount,
                                    currencyCode = currencyCode,
                                    countryCode = expressCheckoutCountryCode.value,
                                    lineItems = buildGooglePayLineItems(surchargeDetails.value, baseAmount, subTotalLabel)
                                )
                                paymentHandler.launchGooglePay(
                                    request = expressCheckoutPaymentRequest!!,
                                    config = googleConfig,
                                    onResult = {result ->
                                        when(result) {
                                            is ExpressCheckoutPaymentResult.Cancelled , is ExpressCheckoutPaymentResult.Failure -> {
                                                CheckoutDetailsHandler.setAmount(amountBeforeSurcharge.value)
                                                viewModel.isBoxPayAnimationLoading.value = false
                                                CheckoutDetailsHandler.setErrorMessage(errorMessage.value)
                                                CheckoutDetailsHandler.setSessionFailed()
                                            }
                                            is ExpressCheckoutPaymentResult.Success -> {
                                                viewModel.onProceedGooglePay(
                                                    result.googleToken ?: "",
                                                    // Send the codes for the surcharge lines the sheet showed
                                                    surchargeList = viewModel.resolveSurchargeList("googlepay")
                                                )
                                            }
                                        }
                                    }
                                )
                            }
                        },
                        onClickAffirm = {
                            if(affirmSurcharges().isNotEmpty()) {
                                selectedMethod.value = "affirm"
                                showUpdatedAmountBottomSheet.value = true
                            } else {
                                startAffirm(baseAmount, baseAmount, viewModel.resolveSurchargeList("buynowpaylater", "Affirm"))
                            }
                        },
                        showApplePay = showApplePayButton,
                        showGooglePay = showGooglePayButton,
                        showRevolutPay = showRevolutPayButton,
                        showAffirm = showAffirmButton,
                        config = googleConfig,
                    )
                }

                if(viewModel.appliedOffers.value.isNotEmpty()) {
                    SectionTitle(stringResource(Res.string.offers_and_discount_title))
                    OfferSection(
                        offers = viewModel.appliedOffers.value,
                        selectedCode = selectedOfferCode,
                        themeColor = buttonColor.value.toComposeColor(),
                        onApply = { offer ->
                            viewModel.removeQRFromView()
                            viewModel.applyOffer(offer.code, baseAmount + discountAmount.value)
                            onSetSelectedOfferCode(offer.code)
                        },
                        onRemove = {
                            viewModel.removeQRFromView()
                            viewModel.removeOffer(discountAmount.value, baseAmount)
                            onSetSelectedOfferCode("")
                        },
                        onViewAll = {
                            viewModel.removeQRFromView()
                            onProceedInstantOfferScreen()
                        },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }

                if(viewModel.recommendedList.value.isNotEmpty() && response.methodFlags.isUPIVisible) {
                    SectionTitle(stringResource(Res.string.recommended_title))
                    PaymentSelectorView(
                        title             = stringResource(Res.string.recently_used_title),
                        icon              = Res.drawable.ic_timer,
                        isExpanded        = openSection == "recommended",
                        setIsExpanded     = {
                            viewModel.removeQRFromView()
                            toggleSection("recommended")
                        },
                        providerList      = viewModel.recommendedList.value,
                        onProceedForward  = { display, instrument, type->
                            viewModel.callUiAnalytics(
                                event = AnalyticsEvents.PAYMENT_METHOD_SELECTED.value,
                                screenName = "MainScreen",
                                message = "Payment Category selected through recommended method"
                            )
                            val surchargeList = viewModel.resolveSurchargeList(surchargeMethod, surchargeNetwork)
                            if(type.equals("upi", true)) {
                                viewModel.postUpiCollectRequest(instrumentRef = instrument, type = "upi/collect", shopperVpa = display, surchargeList =  surchargeList)
                            } else {
                                viewModel.postSavedCardRequest(instrument, false, isPaidUsingSwipeToPay = false)
                            }

                        },
                        drawableResource = Res.drawable.ic_upi,
                        onClickRadio = {
                            viewModel.removeQRFromView()
                            openOnly("recommended")
                            selectedRecommendedInstrumentId.value = it
                            viewModel.callUiAnalytics(
                                event = AnalyticsEvents.PAYMENT_CATEGORY_SELECTED.value,
                                screenName = "MainScreen",
                                message = "Payment Category selected through recommended method"
                            )
                        },
                        buttonTextColor = buttonTextColor.value,
                        buttonColor = buttonColor.value,
                        currencySymbol = currencyCode,
                        amount = amount.value,
                        ctaBorderRadius = ctaBorderRadius.value,
                        selectedId = selectedRecommendedInstrumentId.value,
                        surchargeFee = { provider ->
                            val isUpi = provider.type.equals("upi", true)
                            methodSurchargeFee(
                                surchargeDetails.value,
                                method = if (isUpi) "upi" else "card",
                                network = if (isUpi) "Collect" else provider.brand,
                                isTablet = isTablet
                            )
                        }
                    )
                }

                // --- UPI ---
                if (response.methodFlags.isUPIVisible) {
                    SectionTitle(stringResource(Res.string.pay_by_any_upi_title), isBlocked = "upi" in blockedMethods)
                    BlockedMethodWrapper(isBlocked = "upi" in blockedMethods) {
                        UPIComponent(
                        methodFlags = response.methodFlags,
                        onClickSavedUpiPayButton = {instrumentRef, shopperVpa ->
                            viewModel.callUiAnalytics(
                                event = AnalyticsEvents.PAYMENT_METHOD_SELECTED.value,
                                screenName = "MainScreen",
                                message = "Payment Category selected through saved upi"
                            )
                            val surchargeList = viewModel.resolveSurchargeList(surchargeMethod, "Collect")
                            viewModel.postUpiCollectRequest(instrumentRef = instrumentRef, type = "upi/collect", shopperVpa = shopperVpa, surchargeList = surchargeList)
                        },
                        onClickUpiCollectPayButton = {shopperVpa, saveInstrument->
                            viewModel.callUiAnalytics(
                                event = AnalyticsEvents.PAYMENT_CATEGORY_SELECTED.value,
                                screenName = "MainScreen",
                                message = "Payment Category selected through upi collect"
                            )
                            viewModel.callUiAnalytics(
                                event = AnalyticsEvents.PAYMENT_METHOD_SELECTED.value,
                                screenName = "MainScreen",
                                message = "Payment Category selected through upi collect"
                            )
                            val surchargeList = viewModel.resolveSurchargeList(surchargeMethod, surchargeNetwork)
                            viewModel.postUpiCollectRequest(shopperVpa = shopperVpa, type = "upi/collect", saveInstrument = saveInstrument, surchargeList = surchargeList)
                        },
                        onClickUpiIntentPayButton = {selectedIntent ->
                            viewModel.callUiAnalytics(
                                event = AnalyticsEvents.PAYMENT_CATEGORY_SELECTED.value,
                                screenName = "MainScreen",
                                message = "Payment Category selected through intent"
                            )
                            viewModel.callUiAnalytics(
                                event = AnalyticsEvents.PAYMENT_METHOD_SELECTED.value,
                                screenName = "MainScreen",
                                message = "Payment Category selected through intent"
                            )
                            val surchargeList = viewModel.resolveSurchargeList(surchargeMethod, surchargeNetwork)
                            viewModel.postUpiIntentRequest(selectedIntent = selectedIntent, type = "upi/intent", surchargeList = surchargeList)
                        },
                        onClickUpiQRPayButton = {
                            viewModel.isQRLoaded.value = true
                            val surchargeList = viewModel.resolveSurchargeList("upi", "UpiQr")
                            viewModel.postUPIQrRequest("upi/qr", surchargeList = surchargeList)
                        },
                        savedUpiList = viewModel.upiRecommendedList.value,
                        onClickRadio = {
                            selectedUpiInstrumentId.value = it
                            selectedRecommendedInstrumentId.value = ""
                            viewModel.callUiAnalytics(
                                event = AnalyticsEvents.PAYMENT_CATEGORY_SELECTED.value,
                                screenName = "MainScreen",
                                message = "Payment Category selected through saved upi"
                            )
                        },
                        onErrorLoadingIntent = {message ->
                            viewModel.callUiAnalytics(
                                event = AnalyticsEvents.UPI_APP_NOT_FOUND.value,
                                screenName = "MainScreen",
                                message = "UPI App related messages $message"
                            )
                        },
                        buttonTextColor = buttonTextColor.value,
                        buttonColor = buttonColor.value,
                        currencySymbol = currencyCode,
                        amount = amount.value,
                        ctaBorderRadius = ctaBorderRadius.value,
                        focusedTextInputBorderColor = focusedTextInputBorderColor.value,
                        unfocusedTextInputBorderColor = unfocusedTextInputBorderColor.value,
                        shopperToken = shopperToken.value,
                        selectedId = selectedUpiInstrumentId.value,
                        qrTimer = viewModel.qrTimer.value,
                        qrImage = viewModel.qrImage.value,
                        stopFunctionCall = {
                            viewModel.stopFetchStatusPolling()
                        },
                        onQrExpired = { viewModel.onUpiWindowEnded() },
                        showQROnLoad = showQROnLoad.value,
                        isQRLoaded = viewModel.isQRLoaded.value,
                        onVpaChanged = {
                            // no operation
                        },
                        onClickIntent = {
                            // no operation
                        },
                        isExpanded = openSection == "upi",
                        setIsExpanded = { toggleSection("upi") },
                        collapsedLabel = stringResource(Res.string.upi_info),
                        onExpandSectionChanged = {
                            selectedPaymentNetwork.value = it
                        }
                    )
                    }
                }

                if (response.methodFlags.isUPIOtmVisible) {
                    SectionTitle(stringResource(Res.string.upi_one_time_mandate_title), isBlocked = "upionetimemandate" in blockedMethods)
                    BlockedMethodWrapper(isBlocked = "upionetimemandate" in blockedMethods) {
                        UPIComponent(
                        methodFlags = response.methodFlags,
                        onClickSavedUpiPayButton = {instrumentRef, shopperVpa ->
                            viewModel.callUiAnalytics(
                                event = AnalyticsEvents.PAYMENT_METHOD_SELECTED.value,
                                screenName = "MainScreen",
                                message = "Payment Category selected through saved upi"
                            )
                            val surchargeList = viewModel.resolveSurchargeList(surchargeMethod, "Collect")
                            viewModel.postUpiCollectRequest(instrumentRef = instrumentRef, type = "upiotm/collect", shopperVpa = shopperVpa, surchargeList = surchargeList)
                        },
                        onClickUpiCollectPayButton = {shopperVpa, saveInstrument->
                            viewModel.callUiAnalytics(
                                event = AnalyticsEvents.PAYMENT_CATEGORY_SELECTED.value,
                                screenName = "MainScreen",
                                message = "Payment Category selected through upi collect"
                            )
                            viewModel.callUiAnalytics(
                                event = AnalyticsEvents.PAYMENT_METHOD_SELECTED.value,
                                screenName = "MainScreen",
                                message = "Payment Category selected through upi collect"
                            )
                            val surchargeList = viewModel.resolveSurchargeList(surchargeMethod, surchargeNetwork)
                            viewModel.postUpiCollectRequest(shopperVpa = shopperVpa, type = "upiotm/collect", saveInstrument = saveInstrument, surchargeList = surchargeList)
                        },
                        onClickUpiIntentPayButton = {selectedIntent ->
                            viewModel.callUiAnalytics(
                                event = AnalyticsEvents.PAYMENT_CATEGORY_SELECTED.value,
                                screenName = "MainScreen",
                                message = "Payment Category selected through intent"
                            )
                            viewModel.callUiAnalytics(
                                event = AnalyticsEvents.PAYMENT_METHOD_SELECTED.value,
                                screenName = "MainScreen",
                                message = "Payment Category selected through intent"
                            )
                            val surchargeList = viewModel.resolveSurchargeList(surchargeMethod, surchargeNetwork)
                            viewModel.postUpiIntentRequest(selectedIntent = selectedIntent, type = "upiotm/intent", surchargeList = surchargeList)
                        },
                        onClickUpiQRPayButton = {
                            if(openSection == "upionetimemandate") {
                                viewModel.isQRLoaded.value = true
                                val surchargeList = viewModel.resolveSurchargeList("upionetimemandate", "UpiQrOtm")
                                viewModel.postUPIQrRequest("upiotm/qr", surchargeList = surchargeList)
                            }
                        },
                        savedUpiList = viewModel.upiRecommendedList.value,
                        onClickRadio = {
                            selectedUpiInstrumentId.value = it
                            selectedRecommendedInstrumentId.value = ""
                            viewModel.callUiAnalytics(
                                event = AnalyticsEvents.PAYMENT_CATEGORY_SELECTED.value,
                                screenName = "MainScreen",
                                message = "Payment Category selected through saved upi"
                            )
                        },
                        onErrorLoadingIntent = {message ->
                            viewModel.callUiAnalytics(
                                event = AnalyticsEvents.UPI_APP_NOT_FOUND.value,
                                screenName = "MainScreen",
                                message = "UPI App related messages $message"
                            )
                        },
                        buttonTextColor = buttonTextColor.value,
                        buttonColor = buttonColor.value,
                        currencySymbol = currencyCode,
                        amount = amount.value,
                        ctaBorderRadius = ctaBorderRadius.value,
                        focusedTextInputBorderColor = focusedTextInputBorderColor.value,
                        unfocusedTextInputBorderColor = unfocusedTextInputBorderColor.value,
                        shopperToken = shopperToken.value,
                        selectedId = selectedUpiInstrumentId.value,
                        qrTimer = viewModel.qrTimer.value,
                        qrImage = viewModel.qrImage.value,
                        stopFunctionCall = {
                            viewModel.stopFetchStatusPolling()
                        },
                        onQrExpired = { viewModel.onUpiWindowEnded() },
                        showQROnLoad = showQROnLoad.value,
                        isQRLoaded = viewModel.isQRLoaded.value,
                        onVpaChanged = {
                            // no operation
                        },
                        onClickIntent = {
                            // no operation
                        },
                        isExpanded = openSection == "upionetimemandate",
                        setIsExpanded = { toggleSection("upionetimemandate") },
                        collapsedLabel = stringResource(Res.string.upi_mandate_info),
                        onExpandSectionChanged = {
                            selectedPaymentNetwork.value = it
                        }
                    )
                    }
                }

                // --- More Payment Methods ---
                if (otherPaymentMethodEnabled) {
                    if(!viewModel.cardsRecommendedList.value.isEmpty()) {
                        SectionTitle(stringResource(Res.string.credit_and_debit_card_title))
                        SavedCardComponent(
                            savedCards = viewModel.cardsRecommendedList.value,
                            onProceedForward = { instrumentRef, isSICheckboxChecked ->
                                viewModel.callUiAnalytics(
                                    event = AnalyticsEvents.PAYMENT_CATEGORY_SELECTED.value,
                                    screenName = "MainScreen",
                                    message = "Payment Category selected through saved card"
                                )
                                viewModel.callUiAnalytics(
                                    event = AnalyticsEvents.PAYMENT_METHOD_SELECTED.value,
                                    screenName = "MainScreen",
                                    message = "Payment Category selected through saved card"
                                )
                                viewModel.postSavedCardRequest(instrumentRef = instrumentRef, isSICheckboxChecked = isSICheckboxChecked, isPaidUsingSwipeToPay = false)
                            },
                            onClickAddCard = {
                                viewModel.removeQRFromView()
                                selectedRecommendedInstrumentId.value = ""
                                selectedUpiInstrumentId.value = ""
                                removeMethodSurcharge()
                                viewModel.callUiAnalytics(
                                    event = AnalyticsEvents.PAYMENT_METHOD_SELECTED.value,
                                    screenName = "MainScreen",
                                    message = "Navigated to Add card screen from saved card component"
                                )
                                onProceedCardScreen(false)
                            },
                            onClickDeleteCard = {id , nickname ->
                                viewModel.removeQRFromView()
                                selectedDeleteCardName.value = nickname
                                selectedDeleteCardId.value = id
                                isShowSavedCardDeleteConfirmation.value = true
                            },
                            buttonColor = buttonColor.value,
                            buttonTextColor = buttonTextColor.value,
                            currencySymbol = currencyCode,
                            amount = amount.value,
                            ctaBorderRadius = ctaBorderRadius.value,
                            isSICheckboxChecked = isSICheckboxChecked.value,
                            isSICheckboxEnabled = isSICheckboxEnabled.value,
                            onClickRadio =  {
                                viewModel.removeQRFromView()
                            },
                            onClickEditCard = { id, nickName, cardNumber ->
                                viewModel.removeQRFromView()
                                editCardId.value = id
                                editCardNickName.value = nickName
                                editCardDisplayValue.value = cardNumber
                                showNickNameSaveError.value = false
                    isShowEditNicknameSheet.value = true
                            },
                            isCollapsible = true,
                            isExpanded = openSection == "card",
                            setIsExpanded = {
                                viewModel.removeQRFromView()
                                toggleSection("card")
                            },
                            onSelectedCardChange = { selectedSavedCardId.value = it },
                            surchargeFee = { card ->
                                methodSurchargeFee(surchargeDetails.value, "card", card.brand, isTablet)
                            },
                        )
                    }
                    SectionTitle(
                        if (response.methodFlags.isUPIVisible) stringResource(Res.string.more_payment_options_title)
                        else stringResource(Res.string.payment_options_title)
                    )
                    MorePaymentMethods(
                        blockedMethods   = blockedMethods,
                        methodFlags      = response.methodFlags,
                        currencySymbol = currencyCode,
                        amount = amount.value,
                        ctaBorderRadius = ctaBorderRadius.value,
                        buttonTextColor = buttonTextColor.value,
                        buttonColor = buttonColor.value,
                        walletList = response.walletPaymentMethod.withoutBrands(expressWalletBrands),
                        netBankingList = response.netBankingPaymentMethod,
                        bnplList = response.bnplPaymentMethod.withoutBrands(expressBnplBrands),
                        onNavigateToCard =
                            {
                                viewModel.removeQRFromView()
                                viewModel.callUiAnalytics(
                                    event = AnalyticsEvents.PAYMENT_METHOD_SELECTED.value,
                                    screenName = "MainScreen",
                                    message = "Navigated to Add card screen from normal flow"
                                )
//                                if(isPresentInSurchargeModel(surchargeDetails.value, "card")) {
//                                    selectedMethod.value = "card"
//                                    showUpdatedAmountBottomSheet.value = true
//                                } else{
                                removeMethodSurcharge()
                                onProceedCardScreen(false)
//                                }
                            },
                        onNavigateToWallet      =
                            {
                                viewModel.removeQRFromView()
                                viewModel.callUiAnalytics(
                                    event = AnalyticsEvents.PAYMENT_METHOD_SELECTED.value,
                                    screenName = "MainScreen",
                                    message = "Navigated to Wallet screen"
                                )
//                                if(isPresentInSurchargeModel(surchargeDetails.value, "wallet")) {
//                                    selectedMethod.value = "wallet"
//                                    showUpdatedAmountBottomSheet.value = true
//                                } else{
                                    removeMethodSurcharge()
                                    onProceedWalletScreen(false)
//                                }
                            },
                        onNavigateToNetBanking  =
                            {
                                viewModel.removeQRFromView()
                                viewModel.callUiAnalytics(
                                    event = AnalyticsEvents.PAYMENT_METHOD_SELECTED.value,
                                    screenName = "MainScreen",
                                    message = "Navigated to NetBanking screen"
                                )
//                                if(isPresentInSurchargeModel(surchargeDetails.value, "netbanking")) {
//                                    selectedMethod.value = "netbanking"
//                                    showUpdatedAmountBottomSheet.value = true
//                                } else{
                                    removeMethodSurcharge()
                                    onProceedNetBankingScreen(false)
//                                }
                            },
                        onNavigateToEmi         =
                            {
                                viewModel.removeQRFromView()
                                viewModel.callUiAnalytics(
                                    event = AnalyticsEvents.PAYMENT_METHOD_SELECTED.value,
                                    screenName = "MainScreen",
                                    message = "Navigated to EMI screen"
                                )
//                                if(isPresentInSurchargeModel(surchargeDetails.value, "emi")) {
//                                    selectedMethod.value = "emi"
//                                    showUpdatedAmountBottomSheet.value = true
//                                } else{
                                    removeMethodSurcharge()
                                    onProceedEMIScreen(false)
//                                }
                            },
                        onNavigateToBNPL        =
                            {
                                viewModel.removeQRFromView()
                                viewModel.callUiAnalytics(
                                    event = AnalyticsEvents.PAYMENT_METHOD_SELECTED.value,
                                    screenName = "MainScreen",
                                    message = "Navigated to BNPL screen"
                                )
//                                if(isPresentInSurchargeModel(surchargeDetails.value, "buynowpaylater")) {
//                                    selectedMethod.value = "buynowpaylater"
//                                    showUpdatedAmountBottomSheet.value = true
//                                } else{
//
//                                }
                                removeMethodSurcharge()
                                onProceedBNPLScreen(false)
                            },
                        savedCardsList = viewModel.cardsRecommendedList.value,
                        surchargeList = surchargeDetails.value,
                        onProceedForward = {  _,instrumentValue,type ->
                            val surchargeList = viewModel.resolveSurchargeList(surchargeMethod, surchargeNetwork)
                            viewModel.postWalletOrNetBakingRequest(instrumentValue, type, surchargeList)
                        },
                        // Called for every additional payment method, so the instrument type picks the screen
                        onNavigateToAdditionalMethods = { instrumentType ->
                            val isPix = isPixInstrument(instrumentType)
                            additionalMethodsInstrumentRef.value = instrumentType
                            viewModel.removeQRFromView()
                            viewModel.callUiAnalytics(
                                event = AnalyticsEvents.PAYMENT_METHOD_SELECTED.value,
                                screenName = "MainScreen",
                                message = if (isPix) "Navigated to PIX screen" else "Navigated to PayNow screen"
                            )
                            // With a surcharge, the shopper confirms the new total before the screen opens
                            val method = if (isPix) "pix" else "paynow"
                            when {
                                qrMethodSurcharges(surchargeDetails.value, method).isNotEmpty() -> {
                                    selectedMethod.value = method
                                    showUpdatedAmountBottomSheet.value = true
                                }
                                isPix -> onProceedPixScreen(instrumentType)
                                else -> onProceedPayNowScreen(instrumentType)
                            }
                        },
                        expandedMethod = openSection,
                        setSelectedPaymentMethod = { openOnly(it) },
                        setSelectedPaymentNetwork = {
                            selectedPaymentNetwork.value = it
                        }
                    )
                }

                if (isOrderItemDetailsVisible.value) {
                    SectionTitle(stringResource(Res.string.order_details_title))
                    OrderDetails(
                        totalAmount = amountWithoutSurcharge,
                        itemsArray = response.orderDetails?.items ?: emptyList(),
                        subTotalAmount = response.orderDetails?.subTotalAmount ?: 0.0,
                        shippingAmount = response.orderDetails?.shippingAmount ?: 0.0,
                        taxAmount = response.orderDetails?.taxAmount ?: 0.0,
                        surchargeDetails = surchargeDetails.value,
                        selectedPaymentMethod = surchargeMethod,
                        selectedNetwork = surchargeNetwork,
                        currencySymbol = currencyCode,
                        buttonColor = buttonColor.value,
                    )
                }
                Spacer(Modifier.weight(1f))
                Footer()
            }
        }
    }

    if(boxPayAnimationVisible) {
        ShowLoadingComponent(Modifier.fillMaxSize())
    }

    LaunchedEffect(viewModel.upiIntentUrl.value) {
        if(viewModel.upiIntentUrl.value.isNotEmpty()) {
            launchUpiIntent(
                url = viewModel.upiIntentUrl.value,
                onFailure = {error ->
                    viewModel.lifecycleObserver.stop()
                    viewModel.callUiAnalytics(
                        event = AnalyticsEvents.FAILED_TO_LAUNCH_UPI_INTENT.value,
                        screenName = "MainScreen",
                        message = "UPI intent not launched $error"
                    )
                    viewModel.isBoxPayAnimationLoading.value = false
                    CheckoutDetailsHandler.setSessionFailed()
                    viewModel.upiIntentUrl.value = ""
                },
                onSuccess = {
                    viewModel.isUpiOpening.value = true
                }
            )
        }
    }

    if (isShowEditNicknameSheet.value) {
        ModalBottomSheet(
            onDismissRequest = {
                isShowEditNicknameSheet.value = false
            },
            sheetState = editSavedCardSheetState,
            containerColor = LocalSDKColors.current.background,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
        ) {
            EditCardNickNameContent(
                imageUrl = viewModel.cardsRecommendedList.value.find { it.id == editCardId.value }?.imageUrl ?: "",
                cardDisplayValue = editCardDisplayValue.value,
                initialNickName  = editCardNickName.value,
                buttonColor      = buttonColor.value,
                buttonTextColor  = buttonTextColor.value,
                ctaBorderRadius  = ctaBorderRadius.value,
                onDismiss        = { isShowEditNicknameSheet.value = false },
                isSaving         = isSavingNickName.value,
                showSaveError    = showNickNameSaveError.value,
                onNickNameChange = { showNickNameSaveError.value = false },
                onSave           = { newName ->
                    isSavingNickName.value = true
                    showNickNameSaveError.value = false
                    viewModel.postEditSavedCard(editCardId.value, newName) { success ->
                        isSavingNickName.value = false
                        if (success) isShowEditNicknameSheet.value = false
                        else showNickNameSaveError.value = true
                    }
                }
            )
        }
    }

    if(isToastVisible) {
        AlertDialog(
            onDismissRequest = {
                viewModel.isToastVisible.value = false
            },
            title = {
                Text(
                    stringResource(Res.string.unable_to_remove_card_header),
                    fontFamily = LocalSDKFonts.current.primary
                )
            },
            text = {
                Text(
                    stringResource(Res.string.unable_to_remove_card_desc),
                    fontFamily = LocalSDKFonts.current.primary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.isToastVisible.value = false
                }) {
                    Text(stringResource(Res.string.cancel_cta), fontFamily = LocalSDKFonts.current.primary)
                }
            }
        )
    }

    if(isApplePayUnavailable.value) {
        AlertDialog(
            onDismissRequest = {
                isApplePayUnavailable.value = false
            },
            title = {
                Text(
                    stringResource(Res.string.apple_pay_unavailable_header),
                    fontFamily = LocalSDKFonts.current.primary
                )
            },
            text = {
                Text(
                    stringResource(Res.string.apple_pay_unavailable_desc),
                    fontFamily = LocalSDKFonts.current.primary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    isApplePayUnavailable.value = false
                }) {
                    Text(stringResource(Res.string.cancel_cta), fontFamily = LocalSDKFonts.current.primary)
                }
            }
        )
    }

    if(isShowSavedCardDeleteConfirmation.value) {
        AlertDialog(
            onDismissRequest = {
                isShowSavedCardDeleteConfirmation.value = false
            },
            title = {
                Text(
                    stringResource(Res.string.confirm_to_delete_card_header, selectedDeleteCardName.value),
                    fontFamily = LocalSDKFonts.current.primary,
                    fontSize = 14.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    isShowSavedCardDeleteConfirmation.value = false
                    viewModel.onClickDeleteSavedCard(selectedDeleteCardId.value)
                }) {
                    Text(stringResource(Res.string.yes_cta), fontFamily = LocalSDKFonts.current.primary, fontSize = 14.sp)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    isShowSavedCardDeleteConfirmation.value = false
                }) {
                    Text(stringResource(Res.string.no_cta), fontFamily = LocalSDKFonts.current.primary, fontSize = 14.sp)
                }
            }
        )
    }

    LaunchedEffect(viewModel.proceedToTimer.value) {
        if(viewModel.proceedToTimer.value) {
            viewModel.proceedToTimer.value = false
            viewModel.startFetchStatusPolling("")
            onProceedUPITimerScreen(viewModel.upiId.value)
        }
    }

    LaunchedEffect(viewModel.revolutOrderToken.value) {
        if(viewModel.revolutOrderToken.value.isNotBlank()) {
            paymentHandler.launchRevolutPay(expressCheckoutPaymentRequest!!, config = revolutPay!!, isSandbox = isTestEnv.value) { result ->
                when (result) {
                    is ExpressCheckoutPaymentResult.Cancelled -> {
                        CheckoutDetailsHandler.setAmount(amountBeforeSurcharge.value)
                        viewModel.isBoxPayAnimationLoading.value = false
                        CheckoutDetailsHandler.setErrorMessage(errorMessage.value)
                        CheckoutDetailsHandler.setSessionFailed()
                    }
                    is ExpressCheckoutPaymentResult.Failure -> {
                        CheckoutDetailsHandler.setAmount(amountBeforeSurcharge.value)
                        viewModel.isBoxPayAnimationLoading.value = false
                        CheckoutDetailsHandler.setStatus(TransactionStatusEnum.FAILED.name)
                        CheckoutDetailsHandler.setErrorMessage(errorMessage.value)
                        CheckoutDetailsHandler.setSessionFailed()
                    }
                    is ExpressCheckoutPaymentResult.Success -> {
                        viewModel.startFetchStatusPolling("")
                    }
                }
            }
        }
    }

    if (showUpdatedAmountBottomSheet.value) {
        val subTotalLabel = stringResource(Res.string.sub_total_info)
        ShowUpdateAmountBottomSheet(
            selectedMethod = selectedMethod.value,
            onClickProceed = {
                showUpdatedAmountBottomSheet.value = false
                when (selectedMethod.value) {
                    "card"       -> {
                        onProceedCardScreen(false)
                        selectedMethod.value = ""
                    }
                    "wallet"     -> {
                        onProceedWalletScreen(false)
                        selectedMethod.value = ""
                    }
                    "netbanking" -> {
                        onProceedNetBankingScreen(false)
                        selectedMethod.value = ""
                    }
                    "emi"        -> {
                        onProceedEMIScreen(false)
                        selectedMethod.value = ""
                    }
                    "buynowpaylater"       -> {
                        onProceedBNPLScreen(false)
                        selectedMethod.value = ""
                    }
                    "paynow" -> {
                        onProceedPayNowScreen(additionalMethodsInstrumentRef.value)
                        selectedMethod.value = ""
                    }
                    "pix" -> {
                        onProceedPixScreen(additionalMethodsInstrumentRef.value)
                        selectedMethod.value = ""
                    }
                    "googlepay" -> {
                        viewModel.isBoxPayAnimationLoading.value = true
                        val lineItems = buildGooglePayLineItems(
                            surcharges = surchargeDetails.value,
                            totalAmount = it,
                            subTotalLabel = subTotalLabel
                        )

                        expressCheckoutPaymentRequest = ExpressCheckoutPaymentRequest(
                            amount = it,
                            currencyCode = currencyCode,
                            countryCode = expressCheckoutCountryCode.value,
                            lineItems = lineItems
                        )

                        paymentHandler.launchGooglePay(
                            request = expressCheckoutPaymentRequest,
                            config = googleConfig!!,
                            onResult = {result ->
                                when(result) {
                                    is ExpressCheckoutPaymentResult.Cancelled , is ExpressCheckoutPaymentResult.Failure -> {
                                        CheckoutDetailsHandler.setAmount(amountBeforeSurcharge.value)
                                        selectedMethod.value = ""
                                        viewModel.isBoxPayAnimationLoading.value = false
                                        CheckoutDetailsHandler.setErrorMessage(errorMessage.value)
                                        CheckoutDetailsHandler.setSessionFailed()
                                    }
                                    is ExpressCheckoutPaymentResult.Success -> {
                                        val surchargeList = viewModel.resolveSurchargeList( selectedMethod.value, "")
                                        viewModel.onProceedGooglePay(result.googleToken ?: "", surchargeList)
                                    }
                                }
                            }
                        )
                    }
                    "applepay" -> {
                        startApplePay(
                            it,
                            buildGooglePayLineItems(
                                surcharges = surchargeDetails.value,
                                totalAmount = it,
                                subTotalLabel = subTotalLabel,
                                method = "applepay"
                            )
                        )
                        selectedMethod.value = ""
                    }
                    "revolutpay" -> {
                        val surchargeList = viewModel.resolveSurchargeList(selectedMethod.value, "")
                        viewModel.onClickRevolutPay(surchargeList)
                    }
                    "affirm" -> {
                        val amountToRestore = payableAmount(
                            amountBeforeSurcharge.value - discountAmount.value,
                            surchargeDetails.value, "", "", true
                        )
                        startAffirm(it, amountToRestore, viewModel.resolveSurchargeList("buynowpaylater", "Affirm"))
                        selectedMethod.value = ""
                    }
                }
            },
            onClick = {
                showUpdatedAmountBottomSheet.value = false
                selectedMethod.value = ""
            },
            // The sheet only lists entries without a network, so Affirm's are relabelled for it
            surchargeDetails = when (val method = selectedMethod.value) {
                "affirm" -> affirmSurcharges().map { it.copy(applicableOn = "affirm", network = "") }
                // PayNow and PIX surcharges can carry a network too
                "paynow", "pix" -> qrMethodSurcharges(surchargeDetails.value, method)
                    .map { it.copy(applicableOn = method, network = "") }
                else -> surchargeDetails.value
            },
            currencySymbol = currencyCode,
            // The subtotal carries no surcharge: the sheet lists each one and adds them up
            amount = amountBeforeSurcharge.value - discountAmount.value,
            ctaBorderRadius = ctaBorderRadius.value,
            buttonColor = buttonColor.value,
            buttonTextColor = buttonTextColor.value
        )
    }

    if(showWebView) {
        WebViewScreen(
            url = viewModel.setWebViewUrl.value,
            html = viewModel.setWebViewHtml.value,
            onBackPress = {result ->
                viewModel.callFetchStatus(result ?: "")
                viewModel.setWebViewScreen(false)
            }
        )
    }
    if (viewModel.showNativeOtpBottomSheet.value) {
        NativeOTPBottomSheet(
            sheetState = sheetState,
            onClickCancel = {
                showCancelModal.value = true
                viewModel.isNativeOtpInvalid.value = false
            },
            onClickProceed = {
                viewModel.submitOtp(it, isTestEnv.value)
            },
            onClickResend = {
                viewModel.resendOtp(isTestEnv.value)
            },
            cardBrand = viewModel.cardSelectedNetwork.value,
            onClickUrl = {
                viewModel.showNativeOtpBottomSheet.value = false
                viewModel.setWebViewScreen(true)
                viewModel.isNativeOtpInvalid.value = false
            },
            minOtpField = viewModel.minOtpLength.value,
            maxOtpField = viewModel.maxOtpLength.value,
            isOtpInvalid = viewModel.isNativeOtpInvalid.value,
            isLoading = viewModel.isNativeOtpLoading.value,
            onPageTimerExpired = {
                showCancelModal.value = false
                viewModel.showNativeOtpBottomSheet.value = false
                viewModel.nativeOtpPageExpired()
                viewModel.isNativeOtpInvalid.value = false
            },
            issuerBankName = viewModel.cardIssuerDetails.value,
            cardLast4 = viewModel.cardLast4.value
        )
    }
    if(showCancelModal.value) {
        CancelPaymentModal(
            onNoClick  = { showCancelModal.value = false },
            onYesClick = {
                showCancelModal.value = false
                viewModel.showNativeOtpBottomSheet.value = false
                viewModel.cancelNativeOtpTransaction()
            }
        )
    }
}