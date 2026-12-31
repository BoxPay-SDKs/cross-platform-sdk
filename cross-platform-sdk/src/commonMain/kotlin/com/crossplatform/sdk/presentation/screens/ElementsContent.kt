package com.crossplatform.sdk.presentation.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.crossplatform.sdk.data.handler.BoxPayElementsHandler
import com.crossplatform.sdk.data.handler.CheckoutDetailsHandler
import com.crossplatform.sdk.data.model.AnalyticsEvents
import com.crossplatform.sdk.domain.model.MainScreenModel
import com.crossplatform.sdk.domain.model.PaymentMethodTab
import com.crossplatform.sdk.domain.model.SelectedPaymentMethod
import com.crossplatform.sdk.domain.model.additionalMethodFor
import com.crossplatform.sdk.domain.model.isPixInstrument
import com.crossplatform.sdk.presentation.UiState
import com.crossplatform.sdk.presentation.getDeviceDetails
import com.crossplatform.sdk.presentation.getInstalledUpiApps
import com.crossplatform.sdk.presentation.getPlatformContext
import com.crossplatform.sdk.presentation.isTabletDevice
import com.crossplatform.sdk.presentation.components.BankComponent
import com.crossplatform.sdk.presentation.components.CardComponent
import com.crossplatform.sdk.presentation.components.EditCardNickNameContent
import com.crossplatform.sdk.presentation.components.Footer
import com.crossplatform.sdk.presentation.components.PayButton
import com.crossplatform.sdk.presentation.components.PixComponent
import com.crossplatform.sdk.presentation.components.SavedCardComponent
import com.crossplatform.sdk.presentation.components.ShimmerView
import com.crossplatform.sdk.presentation.components.UPIComponent
import com.crossplatform.sdk.presentation.theme.LocalSDKColors
import com.crossplatform.sdk.presentation.theme.LocalSDKFonts
import com.crossplatform.sdk.presentation.toComposeColor
import com.crossplatform.sdk.presentation.withoutBrands
import com.crossplatform.sdk.presentation.viewmodel.BoxPayElementsViewModel
import crossplatformsdk.cross_platform_sdk.generated.resources.Res
import crossplatformsdk.cross_platform_sdk.generated.resources.upi_unavailable_info
import crossplatformsdk.cross_platform_sdk.generated.resources.confirm_to_delete_card_header
import crossplatformsdk.cross_platform_sdk.generated.resources.method_not_enabled_for_token
import crossplatformsdk.cross_platform_sdk.generated.resources.no_cta
import crossplatformsdk.cross_platform_sdk.generated.resources.pay_cta
import crossplatformsdk.cross_platform_sdk.generated.resources.yes_cta
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

// ─────────────────────────────────────────────────────────────────────────────
// Data classes — replace the 25-parameter flat signature
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Visual/theming configuration shared by all payment method tabs.
 */
internal data class ElementsUiConfig(
    val ctaBorderRadius: Int,
    val buttonColor: String,
    val buttonTextColor: String,
    val focusedBorderColor: String,
    val unfocusedBorderColor: String,
    val currencySymbol: String,
    val amount: Double,
)

/**
 * All state related to the UPI QR code flow.
 */
internal data class QrState(
    val showQROnLoad: Boolean,
    val isQRLoaded: Boolean,
    val qrImage: String,
    val qrTimer: Int,
)

// ─────────────────────────────────────────────────────────────────────────────
// Payment-type string constants — no more magic strings scattered inline
// ─────────────────────────────────────────────────────────────────────────────

private object PaymentTypes {
    const val UPI_COLLECT      = "upi/collect"
    const val UPI_INTENT       = "upi/intent"
    const val UPI_QR           = "upi/qr"
    const val UPI_OTM_COLLECT  = "upiotm/collect"
    const val UPI_OTM_INTENT   = "upiotm/intent"
    const val UPI_OTM_QR       = "upiotm/qr"
    const val NET_BANKING      = "netBanking"

    const val BUY_NOW_PAY_LATER = "buynowpaylater"
    const val WALLET           = "wallet"
}

/** Wallets that are express tabs of their own, so never listed under Wallet. */
internal val EXPRESS_WALLET_BRANDS = setOf("ApplePay", "GooglePay", "RevolutPay")

// ─────────────────────────────────────────────────────────────────────────────
// Root composable
// ─────────────────────────────────────────────────────────────────────────────

@Composable
internal fun ElementsContent(
    viewModel                : BoxPayElementsViewModel,
    handler                  : BoxPayElementsHandler?,
    availableMethods         : List<PaymentMethodTab>,
    isMethodEnabled          : (PaymentMethodTab) -> Boolean,
    upiMethodFlags           : MainScreenModel.MethodFlags,
    selectedMethod           : PaymentMethodTab,
    savedUpiList             : List<SelectedPaymentMethod>,
    savedCardsList : List<SelectedPaymentMethod>,
    isBoxPayProceedButtonVisible: Boolean,
    uiConfig                 : ElementsUiConfig,
    qrState                  : QrState,
    shopperToken             : String,
    onMethodSelected         : (PaymentMethodTab) -> Unit,
    stopFetchStatusPolling   : () -> Unit,
    onQrExpired              : () -> Unit = {},
    postUpiCollectRequest    : (shopperVpa: String, type: String, instrumentRef: String?, saveInstrument: Boolean) -> Unit,
    postUpiIntentRequest     : (selectedIntent: String, type: String) -> Unit,
    postUPIQrRequest         : (type: String) -> Unit,
    onProceedCardRequest     : (Boolean) -> Unit,
) {
    // ── Hoist per-tab selection state here so it survives tab switches ────────
    var selectedUpiInstrumentId     by rememberSaveable { mutableStateOf("") }
    var selectedBankInstrumentId    by rememberSaveable { mutableStateOf("") }
    var selectedWalletInstrumentId  by rememberSaveable { mutableStateOf("") }
    var selectedBnplInstrumentId    by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(Unit) {
        viewModel.isPayable.collect { payable ->
            handler?.setPayable(payable)
        }
    }

    DisposableEffect(Unit) {
        handler?.onSubmit = { viewModel.submitSelectedInstrument() }
        onDispose { handler?.onSubmit = null }
    }

    Column(modifier = Modifier.fillMaxWidth().wrapContentHeight()) {

        // ── Tab bar — hidden when only one method is available ────────────────
        if (availableMethods.size > 1) {
            MethodTabBar(
                methods        = availableMethods,
                selectedMethod = selectedMethod,
                onSelect       = onMethodSelected,
            )
            HorizontalDivider(color = Color(0xFFD3D1C7), thickness = 0.5.dp)
        }

        // ── Body ──────────────────────────────────────────────────────────────
        Column(
            modifier            = Modifier
                .fillMaxWidth()
                // An express tab's button is drawn below by ElementsExpressCheckout
                .padding(horizontal = 16.dp, vertical = if (selectedMethod.isExpressButton) 4.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            AnimatedContent(
                targetState = selectedMethod,
                transitionSpec = {
                    slideInHorizontally(tween(220)) { it / 4 } + fadeIn(tween(180)) togetherWith
                            slideOutHorizontally(tween(200)) { -it / 4 } + fadeOut(tween(150))
                },
                label = "methodScreen",
            ) { method ->
                LaunchedEffect(method) {
                    viewModel.setPaySelection(BoxPayElementsViewModel.PaySelection.None)
                }
                if (!isMethodEnabled(method)) {
                    MethodMessage(Res.string.method_not_enabled_for_token, method)
                } else when (method) {
                    PaymentMethodTab.UPI ->
                        UpiTab(
                            viewModel              = viewModel,
                            upiMethodFlags         = upiMethodFlags,
                            savedUpiList           = savedUpiList,
                            isBoxPayProceedButtonVisible = isBoxPayProceedButtonVisible,
                            uiConfig               = uiConfig,
                            qrState                = qrState,
                            shopperToken           = shopperToken,
                            selectedId             = selectedUpiInstrumentId,
                            onSelectId             = { selectedUpiInstrumentId = it },
                            stopFetchStatusPolling = stopFetchStatusPolling,
                            onQrExpired            = onQrExpired,
                            postUpiCollectRequest  = postUpiCollectRequest,
                            postUpiIntentRequest   = postUpiIntentRequest,
                            postUPIQrRequest       = postUPIQrRequest,
                        )

                    PaymentMethodTab.CARDS ->
                        CardsTab(
                            viewModel            = viewModel,
                            uiConfig             = uiConfig,
                            shopperToken         = shopperToken,
                            onProceedCardRequest = onProceedCardRequest,
                            isBoxPayPayButtonVisible = isBoxPayProceedButtonVisible,
                            savedCardsList = savedCardsList
                        )

                    PaymentMethodTab.NETBANKING ->
                        InstrumentListTab(
                            viewModel            = viewModel,
                            screenName           = "NetBanking Element",
                            analyticsScreenName  = "BoxPayElements NetBanking",
                            errorMessage         = "NetBanking elements not loaded",
                            title                = "All Banks",
                            paymentType          = PaymentTypes.NET_BANKING,
                            uiConfig             = uiConfig,
                            selectedInstrumentId = selectedBankInstrumentId,
                            onSelectId           = { selectedBankInstrumentId = it },
                            isBoxPayProceedButtonVisible = isBoxPayProceedButtonVisible
                        )

                    PaymentMethodTab.WALLET ->
                        InstrumentListTab(
                            viewModel            = viewModel,
                            screenName           = "Wallet Elements",
                            analyticsScreenName  = "BoxPayElements Wallet",
                            errorMessage         = "Wallet elements not loaded",
                            title                = "All Wallets",
                            paymentType          = PaymentTypes.WALLET,
                            uiConfig             = uiConfig,
                            selectedInstrumentId = selectedWalletInstrumentId,
                            onSelectId           = { selectedWalletInstrumentId = it },
                            isBoxPayProceedButtonVisible = isBoxPayProceedButtonVisible
                        )

                    PaymentMethodTab.BUYNOWPAYLATER ->
                        InstrumentListTab(
                            viewModel            = viewModel,
                            screenName           = "BNPL Element",
                            analyticsScreenName  = "BoxPayElements BNPL",
                            errorMessage         = "BNPL elements not loaded",
                            title                = "All Banks",
                            paymentType          = PaymentTypes.BUY_NOW_PAY_LATER,
                            uiConfig             = uiConfig,
                            selectedInstrumentId = selectedBnplInstrumentId,
                            onSelectId           = { selectedBnplInstrumentId = it },
                            isBoxPayProceedButtonVisible = isBoxPayProceedButtonVisible
                        )

                    PaymentMethodTab.EMI ->
                        EmiTab()

                    PaymentMethodTab.GOOGLEPAY,
                    PaymentMethodTab.APPLEPAY,
                    PaymentMethodTab.REVOLUTPAY,
                    PaymentMethodTab.AFFIRM -> Unit

                    PaymentMethodTab.PAYNOW, PaymentMethodTab.PIX -> upiMethodFlags.additionalMethodFor(method)?.let { additional ->
                        AdditionalMethodTab(
                            viewModel                    = viewModel,
                            instrumentType               = additional.instrumentTypeValue,
                            uiConfig                     = uiConfig,
                            isBoxPayProceedButtonVisible = isBoxPayProceedButtonVisible,
                        )
                    }
                }
            }
        }
    }
}

/** Shown in place of a method that cannot be used. */
@Composable
internal fun MethodMessage(
    message : StringResource,
    method  : PaymentMethodTab,
    modifier: Modifier = Modifier,
) {
    Text(
        text       = stringResource(message, method.displayName),
        fontFamily = LocalSDKFonts.current.primary,
        fontSize   = 14.sp,
        color      = LocalSDKColors.current.textPrimary,
        modifier   = modifier.fillMaxWidth().padding(vertical = 8.dp),
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// UPI Tab
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun UpiTab(
    viewModel              : BoxPayElementsViewModel,
    upiMethodFlags         : MainScreenModel.MethodFlags,
    savedUpiList           : List<SelectedPaymentMethod>,
    isBoxPayProceedButtonVisible: Boolean,
    uiConfig               : ElementsUiConfig,
    qrState                : QrState,
    shopperToken           : String,
    selectedId             : String,
    onSelectId             : (String) -> Unit,
    stopFetchStatusPolling : () -> Unit,
    onQrExpired            : () -> Unit = {},
    postUpiCollectRequest  : (shopperVpa: String, type: String, instrumentRef: String?, saveInstrument: Boolean) -> Unit,
    postUpiIntentRequest   : (selectedIntent: String, type: String) -> Unit,
    postUPIQrRequest       : (type: String) -> Unit,
) {
    val isOtm = upiMethodFlags.isUPIOtmCollectVisible

    val isIos = getDeviceDetails().browser.equals("ios", true)
    val context = getPlatformContext()
    val hasUpiApps = remember(context) { getInstalledUpiApps(context).isNotEmpty() }
    val hasUpiOption = savedUpiList.isNotEmpty() ||
            ((upiMethodFlags.isUPIIntentVisible || upiMethodFlags.isUPIOtmIntentVisible) && (hasUpiApps || !isIos)) ||
            upiMethodFlags.isUPICollectVisible || upiMethodFlags.isUPIOtmCollectVisible ||
            ((upiMethodFlags.isUPIQRVisible || upiMethodFlags.isUPIOtmQRVisible) && isTabletDevice())

    if (!hasUpiOption) {
        Column {
            Text(
                text = stringResource(Res.string.upi_unavailable_info),
                fontFamily = LocalSDKFonts.current.primary,
                fontSize = 14.sp,
            )
            Footer()
        }
        return
    }

    Column {
        UPIComponent(
            methodFlags               = upiMethodFlags,
            onClickSavedUpiPayButton  = { instrumentRef, shopperVpa ->
                viewModel.setPaySelection(
                    BoxPayElementsViewModel.PaySelection.SavedUpi(instrumentRef, shopperVpa)
                )
                viewModel.callUiAnalytics(
                    AnalyticsEvents.PAYMENT_METHOD_SELECTED.value,
                    "Boxpay elements upi",
                    "Payment Category selected through saved upi",
                )
                postUpiCollectRequest(shopperVpa, PaymentTypes.UPI_COLLECT, instrumentRef, false)
            },
            onVpaChanged = { vpa ->
                viewModel.setPaySelection(BoxPayElementsViewModel.PaySelection.UpiCollect(vpa))
            },
            onClickUpiCollectPayButton = { shopperVpa, saveInstrument ->
                viewModel.callUiAnalytics(
                    AnalyticsEvents.PAYMENT_CATEGORY_SELECTED.value,
                    "Boxpay elements upi",
                    "Payment Category selected through upi collect",
                )
                viewModel.callUiAnalytics(
                    AnalyticsEvents.PAYMENT_METHOD_SELECTED.value,
                    "Boxpay elements upi",
                    "Payment Category selected through upi collect",
                )
                postUpiCollectRequest(
                    shopperVpa,
                    if (isOtm) PaymentTypes.UPI_OTM_COLLECT else PaymentTypes.UPI_COLLECT,
                    null,
                    saveInstrument,
                )
            },
            onClickUpiIntentPayButton = { selectedIntent ->
                viewModel.callUiAnalytics(
                    AnalyticsEvents.PAYMENT_CATEGORY_SELECTED.value,
                    "Boxpay elements upi",
                    "Payment Category selected through intent",
                )
                viewModel.callUiAnalytics(
                    AnalyticsEvents.PAYMENT_METHOD_SELECTED.value,
                    "Boxpay elements upi",
                    "Payment Category selected through intent",
                )
                postUpiIntentRequest(
                    selectedIntent,
                    if (isOtm) PaymentTypes.UPI_OTM_INTENT else PaymentTypes.UPI_INTENT,
                )
            },
            onClickUpiQRPayButton = {
                postUPIQrRequest(if (isOtm) PaymentTypes.UPI_OTM_QR else PaymentTypes.UPI_QR)
            },
            savedUpiList   = savedUpiList,
            onClickRadio   = { id ->
                onSelectId(id)
                viewModel.callUiAnalytics(
                    AnalyticsEvents.PAYMENT_CATEGORY_SELECTED.value,
                    "MainScreen",
                    "Payment Category selected through saved upi",
                )
            },
            onErrorLoadingIntent = { message ->
                viewModel.callUiAnalytics(
                    AnalyticsEvents.UPI_APP_NOT_FOUND.value,
                    "Boxpay elements upi",
                    "UPI App related messages $message",
                )
            },
            buttonTextColor                = uiConfig.buttonTextColor,
            buttonColor                    = uiConfig.buttonColor,
            currencySymbol                 = uiConfig.currencySymbol,
            amount                         = uiConfig.amount,
            ctaBorderRadius                = uiConfig.ctaBorderRadius,
            focusedTextInputBorderColor    = uiConfig.focusedBorderColor,
            unfocusedTextInputBorderColor  = uiConfig.unfocusedBorderColor,
            shopperToken                   = shopperToken,
            selectedId                     = selectedId,
            qrTimer                        = qrState.qrTimer,
            qrImage                        = qrState.qrImage,
            stopFunctionCall               = stopFetchStatusPolling,
            onQrExpired                    = onQrExpired,
            showQROnLoad                   = qrState.showQROnLoad,
            isQRLoaded                     = qrState.isQRLoaded,
            isBoxPayPayButtonVisible       = isBoxPayProceedButtonVisible,
            onClickIntent = {
                viewModel.setPaySelection(BoxPayElementsViewModel.PaySelection.UpiIntent(it))
            },
            isExpanded = true,
            setIsExpanded = {

            },
            collapsedLabel = "",
            onExpandSectionChanged = {

            },
            isCollapsible = false
        )
        Footer()
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Cards Tab
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun CardsTab(
    viewModel            : BoxPayElementsViewModel,
    uiConfig             : ElementsUiConfig,
    shopperToken         : String,
    isBoxPayPayButtonVisible : Boolean,
    onProceedCardRequest     : (Boolean) -> Unit,
    savedCardsList           : List<SelectedPaymentMethod>,
) {
    // ── Flows from the checkout-details handler ────────────────────────────
    val isSICheckboxChecked    by CheckoutDetailsHandler.isSICheckboxCheckedFlow.collectAsStateWithLifecycle()
    val isSICheckboxEnabled    by CheckoutDetailsHandler.isSICheckboxEnabledFlow.collectAsStateWithLifecycle()
    val isSubscriptionCheckout by CheckoutDetailsHandler.isSubscriptionCheckoutFlow.collectAsStateWithLifecycle()
    val subscription           by CheckoutDetailsHandler.subscriptionFlow.collectAsStateWithLifecycle()
    val isTestEnv              by CheckoutDetailsHandler.isTestEnvFlow.collectAsStateWithLifecycle()
    val isShowEditNicknameSheet = remember { mutableStateOf(false) }
    val editCardId = remember { mutableStateOf("") }
    val editCardNickName = remember { mutableStateOf("") }
    val editCardDisplayValue = remember { mutableStateOf("") }
    val isSavingNickName = remember { mutableStateOf(false) }
    val showNickNameSaveError = remember { mutableStateOf(false) }

    // Local copy synced with the external source of truth
    var isSiCheckBoxChecked by remember { mutableStateOf(isSICheckboxChecked) }
    LaunchedEffect(isSICheckboxChecked) { isSiCheckBoxChecked = isSICheckboxChecked }

    val isSubscriptionDetailsVisible = isSubscriptionCheckout && isSiCheckBoxChecked

    if (savedCardsList.isEmpty()) {
        // ── No saved cards: show the new-card form directly ──────────────────
        LaunchedEffect(Unit) {
            viewModel.setPaySelection(BoxPayElementsViewModel.PaySelection.Card)
        }

        NewCardForm(
            viewModel                    = viewModel,
            uiConfig                     = uiConfig,
            shopperToken                 = shopperToken,
            isBoxPayPayButtonVisible     = isBoxPayPayButtonVisible,
            onProceedCardRequest         = onProceedCardRequest,
            isSiCheckBoxChecked          = isSiCheckBoxChecked,
            isSICheckboxEnabled          = isSICheckboxEnabled,
            isSubscriptionCheckout       = isSubscriptionCheckout,
            isSubscriptionDetailsVisible = isSubscriptionDetailsVisible,
            subscription                 = subscription,
            isTestEnv                    = isTestEnv,
            onSiCheckBoxChanged          = { isSiCheckBoxChecked = it },
        )
    } else {
        // ── Saved cards present ───────────────────────────────────────────────

        // Which saved card is currently highlighted (empty = none)
        var selectedSavedCardId    by rememberSaveable { mutableStateOf("") }
        // Whether the inline "Add New Card" form is open
        var isAddNewCardExpanded   by rememberSaveable { mutableStateOf(false) }

        val selectedDeleteCardId = remember {
            mutableStateOf("")
        }
        val isShowSavedCardDeleteConfirmation = remember {
            mutableStateOf(false)
        }
        val selectedDeleteCardName = remember {
            mutableStateOf("")
        }

        // Keep PaySelection in sync with the expanded state
        LaunchedEffect(isAddNewCardExpanded) {
            if (isAddNewCardExpanded) {
                viewModel.setPaySelection(BoxPayElementsViewModel.PaySelection.Card)
            } else if (selectedSavedCardId.isEmpty()) {
                viewModel.setPaySelection(BoxPayElementsViewModel.PaySelection.None)
            }
        }

        Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            SavedCardComponent(
                savedCards     = viewModel.cardsRecommendedList.value,
                onClickRadio = {
                    isAddNewCardExpanded = false        // collapse new-card form
                    viewModel.cardValid.value = true
                    viewModel.callUiAnalytics(
                        event      = AnalyticsEvents.PAYMENT_CATEGORY_SELECTED.value,
                        screenName = "MainScreen",
                        message    = "Payment Category selected through saved card",
                    )
                },
                onProceedForward = { instrumentRef, siChecked ->
                    viewModel.callUiAnalytics(
                        event      = AnalyticsEvents.PAYMENT_CATEGORY_SELECTED.value,
                        screenName = "MainScreen",
                        message    = "Payment Category selected through saved card",
                    )
                    viewModel.callUiAnalytics(
                        event      = AnalyticsEvents.PAYMENT_METHOD_SELECTED.value,
                        screenName = "MainScreen",
                        message    = "Payment Category selected through saved card",
                    )
                    viewModel.postSavedCardRequest(
                        instrumentRef      = instrumentRef,
                        isSICheckboxChecked = siChecked,
                    )
                },

                // ── "Add New Card" button tapped → toggle the inline form ─────
                onClickAddCard = {
                    isAddNewCardExpanded = !isAddNewCardExpanded
                    if (isAddNewCardExpanded) {
                        // Deselect every saved-card radio button
                        selectedSavedCardId = ""
                        viewModel.cardValid.value = false
                    }
                },

                // ── Delete card ───────────────────────────────────────────────
                onClickDeleteCard = { id, displayName ->
                    selectedDeleteCardName.value = displayName
                    selectedDeleteCardId.value = id
                    isShowSavedCardDeleteConfirmation.value = true
                },

                // ── Theme / amounts from uiConfig ─────────────────────────────
                buttonColor         = uiConfig.buttonColor,
                buttonTextColor     = uiConfig.buttonTextColor,
                currencySymbol      = uiConfig.currencySymbol,
                amount              = uiConfig.amount,
                ctaBorderRadius     = uiConfig.ctaBorderRadius,
                isSICheckboxChecked = isSiCheckBoxChecked,
                isSICheckboxEnabled = isSICheckboxEnabled,
                isBoxPayPayButtonVisible = isBoxPayPayButtonVisible,
                onClickEditCard = { id, nickName, cardNumber->
                    viewModel.removeQRFromView()
                    editCardId.value = id
                    editCardNickName.value = nickName
                    editCardDisplayValue.value = cardNumber
                    showNickNameSaveError.value = false
                    isShowEditNicknameSheet.value = true
                }
            )

            // ── Expandable new-card form ──────────────────────────────────────
            AnimatedVisibility(
                visible = isAddNewCardExpanded,
                enter   = expandVertically(animationSpec = tween(250)) + fadeIn(tween(200)),
                exit    = shrinkVertically(animationSpec = tween(200)) + fadeOut(tween(150)),
            ) {
                NewCardForm(
                    viewModel                    = viewModel,
                    uiConfig                     = uiConfig,
                    shopperToken                 = shopperToken,
                    isBoxPayPayButtonVisible     = isBoxPayPayButtonVisible,
                    onProceedCardRequest         = onProceedCardRequest,
                    isSiCheckBoxChecked          = isSiCheckBoxChecked,
                    isSICheckboxEnabled          = isSICheckboxEnabled,
                    isSubscriptionCheckout       = isSubscriptionCheckout,
                    isSubscriptionDetailsVisible = isSubscriptionDetailsVisible,
                    subscription                 = subscription,
                    isTestEnv                    = isTestEnv,
                    onSiCheckBoxChanged          = { isSiCheckBoxChecked = it },
                )
            }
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
        if(isShowEditNicknameSheet.value) {
            Dialog(
                onDismissRequest = {
                    isShowEditNicknameSheet.value = false
                },
                properties = DialogProperties(
                    usePlatformDefaultWidth = false,   // so we control the width ourselves
                    dismissOnBackPress = true,
                    dismissOnClickOutside = true,
                )
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = LocalSDKColors.current.background,
                ) {
                    Box(Modifier.padding(horizontal = 20.dp, vertical = 20.dp)) {
                        EditCardNickNameContent(
                            imageUrl         = viewModel.cardsRecommendedList.value
                                .find { it.id == editCardId.value }?.imageUrl ?: "",
                            cardDisplayValue = editCardDisplayValue.value,
                            initialNickName  = editCardNickName.value,
                            buttonColor      = uiConfig.buttonColor,
                            buttonTextColor  = uiConfig.buttonTextColor,
                            ctaBorderRadius  = uiConfig.ctaBorderRadius,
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
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// New-card form — extracted so it can be reused in both branches of CardsTab
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun NewCardForm(
    viewModel                    : BoxPayElementsViewModel,
    uiConfig                     : ElementsUiConfig,
    shopperToken                 : String,
    isBoxPayPayButtonVisible     : Boolean,
    onProceedCardRequest         : (Boolean) -> Unit,
    isSiCheckBoxChecked          : Boolean,
    isSICheckboxEnabled          : Boolean,
    isSubscriptionCheckout       : Boolean,
    isSubscriptionDetailsVisible : Boolean,
    subscription                 : List<Pair<String, String>>?,
    isTestEnv                    : Boolean,
    onSiCheckBoxChanged          : (Boolean) -> Unit,
) {
    CardComponent(
        isSICheckboxChecked          = isSiCheckBoxChecked,
        isSICheckboxEnabled          = isSICheckboxEnabled,
        isSubscriptionCheckout       = isSubscriptionCheckout,
        isSubscriptionDetailsVisible = isSubscriptionDetailsVisible,
        onClickCheckBoxItem          = onSiCheckBoxChanged,
        onClickShowKnowMoreDialog    = { viewModel.showKnowMoreDialog.value = true },
        onClickCVVInfo               = { viewModel.showCvvInfo.value = true },
        onClickSavedCardCheckBox     = {
            viewModel.isSavedCardCheckBoxClicked.value =
                !viewModel.isSavedCardCheckBoxClicked.value
        },
        shopperToken     = shopperToken,
        subscription     = subscription,
        currencySymbol   = uiConfig.currencySymbol,

        // Card field values
        cardNumberText     = viewModel.cardNumberText.value,
        cardHolderNameText = viewModel.cardHolderNameText.value,
        cardExpiryText     = viewModel.cardExpiryText.value,
        cardCvvText        = viewModel.cardCvvText.value,
        cardNickNameText   = viewModel.cardNickNameText.value,

        // Error flags
        cardNumberError     = viewModel.cardNumberError.value,
        cardHolderNameError = viewModel.cardHolderNameError.value,
        cardExpiryError     = viewModel.cardExpiryError.value,
        cardCvvError        = viewModel.cardCvvError.value,

        // Constraints
        maxCardNumberLength = viewModel.maxCardNumberLength.value,
        maxCvvLength        = viewModel.maxCvvLength.value,

        // Change handlers
        handleCardNumberChange = {
            viewModel.handleCardNumberChange(it, isTestEnv = isTestEnv)
        },
        handleCardHolderNameChange = {
            viewModel.cardHolderNameText.value = it
            if (it.isNotBlank()) viewModel.cardHolderNameError.value = false
            viewModel.checkCardValid(isTestEnv)
        },
        handleCardNickNameChange = {
            viewModel.cardNickNameText.value = it
        },
        handleExpiryChange = {
            viewModel.handleExpiryChange(it, isTestEnv)
        },
        handleCvvChange = { cvv ->
            viewModel.cardCvvText.value = cvv
            viewModel.cardCvvError.value = cvv.length < viewModel.maxCvvLength.value
            viewModel.cardCvvErrorText.value = when {
                cvv.isEmpty()                              -> "Required"
                cvv.length < viewModel.maxCvvLength.value -> "Invalid CVV"
                else                                       -> ""
            }
            viewModel.checkCardValid(isTestEnv)
        },

        cardSelectedIcon = viewModel.cardSelectedIcon.value,

        // Clear-error callbacks
        setCardNumberError     = { viewModel.cardNumberError.value = false },
        setCardHolderNameError = { viewModel.cardHolderNameError.value = false },
        setCardExpiryError     = { viewModel.cardExpiryError.value = false },
        setCardCvvError        = { viewModel.cardCvvError.value = false },

        // Blur / validation callbacks
        onBlurCardNumber = {
            val cleaned = viewModel.cardNumberText.value.filter { it.isDigit() }
            viewModel.cardNumberError.value = cleaned.isEmpty() ||
                    (!isTestEnv && (!viewModel.methodEnabled.value || !viewModel.cardNumberValid.value))
            viewModel.cardNumberErrorText.value = when {
                cleaned.isEmpty()                -> "Required"
                !viewModel.methodEnabled.value   -> "This card is not supported for the payment"
                !viewModel.cardNumberValid.value -> "Invalid card number"
                else                             -> ""
            }
        },
        onBlurCardName = {
            viewModel.cardHolderNameError.value     = viewModel.cardHolderNameText.value.trim().isEmpty()
            viewModel.cardHolderNameErrorText.value =
                if (viewModel.cardHolderNameError.value) "Required" else ""
        },
        onBlurCardExpiry = {
            viewModel.cardExpiryError.value    = viewModel.cardExpiryText.value.length < 4 || !viewModel.cardExpiryValid.value
            viewModel.cardExpiryErrorText.value = when {
                viewModel.cardExpiryText.value.isEmpty() -> "Required"
                else                     -> "Invalid Expiry"
            }
        },
        onBlurCardCVV = {
            viewModel.cardCvvError.value     = viewModel.cardCvvText.value.length < viewModel.maxCvvLength.value
            viewModel.cardCvvErrorText.value =
                if (viewModel.cardCvvText.value.isEmpty()) "Required" else "Invalid CVV"
        },

        // Error text strings
        cardNumberErrorText     = viewModel.cardNumberErrorText.value,
        cardHolderNameErrorText = viewModel.cardHolderNameErrorText.value,
        cardExpiryErrorText     = viewModel.cardExpiryErrorText.value,
        cardCvvErrorText        = viewModel.cardCvvErrorText.value,

        amount                       = uiConfig.amount,
        cardValid                    = viewModel.cardValid.value,
        postCardRequest              = onProceedCardRequest,
        buttonColor                  = uiConfig.buttonColor,
        buttonTextColor              = uiConfig.buttonTextColor,
        ctaBorderRadius              = uiConfig.ctaBorderRadius,
        unfocusedTextInputBorderColor = uiConfig.unfocusedBorderColor,
        focusedTextInputBorderColor   = uiConfig.focusedBorderColor,
        isBoxPayPayButtonVisible     = isBoxPayPayButtonVisible,
        isSavedCardCheckBoxClicked   = viewModel.isSavedCardCheckBoxClicked.value,
        modifier                     = Modifier.fillMaxWidth().wrapContentHeight(),
        normalCheckout               = false,
        appliedSurcharge             = viewModel.appliedSurcharge.value,
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// Generic instrument-list tab (NetBanking / Wallet / BNPL)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun InstrumentListTab(
    viewModel            : BoxPayElementsViewModel,
    screenName           : String,      // used in analytics
    analyticsScreenName  : String,      // crash-event screen name
    errorMessage         : String,      // crash-event message prefix
    title                : String,      // header shown inside BankComponent
    paymentType          : String,      // passed to postOtherRequest
    uiConfig             : ElementsUiConfig,
    selectedInstrumentId : String,
    onSelectId           : (String) -> Unit,
    isBoxPayProceedButtonVisible: Boolean
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // Loaded by the tab itself, so it also works when this is the first or only method
    LaunchedEffect(paymentType) { viewModel.loadBanksList(paymentType) }

    when (uiState) {
        is UiState.Error -> {
            val message = (uiState as UiState.Error).message
            Text("Something went wrong. Please try again.")
            LaunchedEffect(message) {
                viewModel.callUiAnalytics(
                    event      = AnalyticsEvents.SDK_CRASH.value,
                    screenName = analyticsScreenName,
                    message    = "$errorMessage $message",
                )
            }
        }

        UiState.Loading ->
            ShimmerView(modifier = Modifier.fillMaxWidth().wrapContentHeight())

        is UiState.Success -> {
            val allItems = (uiState as UiState.Success).data
            val list = if (paymentType == PaymentTypes.WALLET) {
                allItems.withoutBrands(EXPRESS_WALLET_BRANDS)
            } else allItems
            BankComponent(
                modifier                      = Modifier.fillMaxWidth().height(400.dp).verticalScroll(rememberScrollState()),
                list                          = list,
                buttonColor                   = uiConfig.buttonColor,
                buttonTextColor               = uiConfig.buttonTextColor,
                unfocusedTextInputBorderColor = uiConfig.unfocusedBorderColor,
                focusedTextInputBorderColor   = uiConfig.focusedBorderColor,
                selectedInstrumentId          = selectedInstrumentId,
                onClickRadio                  = { id, _  ->
                    onSelectId(id)
                    viewModel.setPaySelection(
                        BoxPayElementsViewModel.PaySelection.Instrument(value = id, type = paymentType)
                    )
                    viewModel.callUiAnalytics(
                        event      = AnalyticsEvents.PAYMENT_CATEGORY_SELECTED.value,
                        screenName = screenName,
                        message    = "payment category selected",
                    )
                },
                searchQuery      = viewModel.netBankingSearchQuery.value,
                onSetSearchQuery = { viewModel.onSearch(it) },
                onProceedForward = {_, instrumentRef, _ ->
                    viewModel.setPaySelection(
                        BoxPayElementsViewModel.PaySelection.Instrument(value = instrumentRef, type = paymentType)
                    )
                    viewModel.postOtherRequest(instrumentRef, paymentType) },
                amount           = uiConfig.amount,
                currencySymbol   = uiConfig.currencySymbol,
                ctaBorderRadius  = uiConfig.ctaBorderRadius,
                title            = title,
                isBoxPayPayButtonVisible = isBoxPayProceedButtonVisible,
                surchargeList = emptyList()
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// EMI Tab — placeholder until the feature is implemented
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun EmiTab() {
    EMIScreen(
        modifier =  Modifier.fillMaxWidth().height(400.dp),
        onBackPress = {},
        isAutoNavigationEnabled = false,
        onExitCheckout = {}
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// Additional methods Tab (PayNow, PIX, ...)
// ─────────────────────────────────────────────────────────────────────────────

/** PIX shows its CPF form; PayNow waits for the pay button, so opening a tab starts no payment. */
@Composable
private fun AdditionalMethodTab(
    viewModel                    : BoxPayElementsViewModel,
    instrumentType               : String,
    uiConfig                     : ElementsUiConfig,
    isBoxPayProceedButtonVisible : Boolean,
) {
    LaunchedEffect(instrumentType) {
        viewModel.setPaySelection(BoxPayElementsViewModel.PaySelection.Additional(instrumentType))
    }
    val qrImage = viewModel.qrImage.value
    val expirySec = viewModel.qrTimer.value.toLong()
    val onPay = { viewModel.postAdditionalRequest(instrumentType) }

    Column {
        if (isPixInstrument(instrumentType)) {
            PixComponent(
                cpf                  = viewModel.cpf.value,
                onCpfChange          = { viewModel.cpf.value = it },
                qrImage              = qrImage,
                expirySec            = expirySec,
                copyCode             = viewModel.copyCode.value,
                isExpired            = viewModel.isQrExpired.value,
                onPay                = onPay,
                onChangeCpf          = { viewModel.removeQRFromView() },
                onExpired            = { viewModel.onQrExpired() },
                amount               = uiConfig.amount,
                currencySymbol       = uiConfig.currencySymbol,
                buttonColor          = uiConfig.buttonColor,
                buttonTextColor      = uiConfig.buttonTextColor,
                ctaBorderRadius      = uiConfig.ctaBorderRadius,
                focusedBorderColor   = uiConfig.focusedBorderColor,
                unfocusedBorderColor = uiConfig.unfocusedBorderColor,
                isPayButtonVisible   = isBoxPayProceedButtonVisible,
            )
        } else if (qrImage.isNotEmpty()) {
            PayNowQr(
                qrImage      = qrImage,
                expirySec    = expirySec,
                buttonColor  = uiConfig.buttonColor,
                borderRadius = uiConfig.ctaBorderRadius,
                onExpired    = { viewModel.onQrExpired() },
                modifier     = Modifier,
            )
        } else if (viewModel.isQrExpired.value) {
            PayNowExpiredState(
                buttonColor     = uiConfig.buttonColor,
                buttonTextColor = uiConfig.buttonTextColor,
                borderRadius    = uiConfig.ctaBorderRadius,
                onGetNewQr      = onPay,
                modifier        = Modifier,
            )
        } else if (isBoxPayProceedButtonVisible) {
            PayButton(
                text            = stringResource(Res.string.pay_cta),
                modifier        = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(uiConfig.ctaBorderRadius.dp))
                    .background(uiConfig.buttonColor.toComposeColor())
                    .clickable { onPay() },
                amount          = uiConfig.amount,
                currencySymbol  = uiConfig.currencySymbol,
                isValid         = true,
                buttonTextColor = uiConfig.buttonTextColor,
            )
        }
        Footer()
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Tab bar
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun MethodTabBar(
    methods        : List<PaymentMethodTab>,
    selectedMethod : PaymentMethodTab?,
    onSelect       : (PaymentMethodTab) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .horizontalScroll(rememberScrollState()),
    ) {
        methods.forEach { method ->
            // Compute stable label string once per item, not per recomposition
            val indicatorLabel = remember(method) { "indicator_$method" }
            val isSelected     = method == selectedMethod

            val indicatorW by animateDpAsState(
                targetValue   = if (isSelected) 60.dp else 0.dp,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label         = indicatorLabel,
            )

            Column(
                modifier            = Modifier
                    .widthIn(min = 80.dp)
                    .fillMaxHeight()
                    .clickable { onSelect(method) }
                    .padding(horizontal = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom,
            ) {
                Text(
                    text       = if (method.isExpressButton) method.displayName.uppercase() else method.name,
                    fontFamily = LocalSDKFonts.current.primary,
                    fontSize   = 14.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color      = if (isSelected) Color(0xFF1CA672) else Color(0xFF5F5E5A),
                    modifier   = Modifier.padding(bottom = 8.dp),
                )
                Box(
                    modifier = Modifier
                        .width(indicatorW)
                        .height(2.dp)
                        .background(
                            color = Color(0xFF1CA672),
                            shape = RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp),
                        )
                )
            }
        }
    }
}