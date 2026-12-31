package com.crossplatform.sdk.presentation.screens

import crossplatformsdk.cross_platform_sdk.generated.resources.something_went_wrong
import com.crossplatform.sdk.domain.model.visibleTabs
import crossplatformsdk.cross_platform_sdk.generated.resources.no_selected_method_for_token
import crossplatformsdk.cross_platform_sdk.generated.resources.Res
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.crossplatform.sdk.data.handler.BoxPayElementsHandler
import com.crossplatform.sdk.data.handler.CheckoutDetailsHandler
import com.crossplatform.sdk.data.model.AnalyticsEvents
import com.crossplatform.sdk.domain.model.MainScreenModel
import com.crossplatform.sdk.domain.model.PaymentMethodTab
import com.crossplatform.sdk.domain.model.additionalMethodFor
import com.crossplatform.sdk.presentation.BackHandler
import com.crossplatform.sdk.presentation.UiState
import com.crossplatform.sdk.presentation.components.CvvInfoBottomSheet
import com.crossplatform.sdk.presentation.components.KnowMoreBottomSheet
import com.crossplatform.sdk.presentation.components.NativeOTPBottomSheet
import com.crossplatform.sdk.presentation.components.NativeOtpExpiredBottomSheet
import com.crossplatform.sdk.presentation.components.ShimmerView
import com.crossplatform.sdk.presentation.components.ShowLoadingComponent
import com.crossplatform.sdk.presentation.theme.LocalSDKFonts
import com.crossplatform.sdk.presentation.viewmodel.BoxPayElementsViewModel
import com.crossplatform.sdk.presentation.withoutBrands
import org.koin.compose.viewmodel.koinViewModel
import com.crossplatform.sdk.presentation.theme.LocalSDKColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BoxPayElementsComponent(
    paymentMethodList : List<PaymentMethodTab>,
    isBoxPayProceedButtonVisible : Boolean,
    shopperToken : String,
    handler: BoxPayElementsHandler? = null
) {
    val viewModel : BoxPayElementsViewModel = koinViewModel()
    val screenState by viewModel.state.collectAsStateWithLifecycle()
    val boxPayAnimationVisible by viewModel.isBoxPayAnimationLoading.collectAsStateWithLifecycle()
    val showWebView by viewModel.showWebViewScreen.collectAsStateWithLifecycle()


    // ── CheckoutDetailsHandler fields ──────────────────────────────────────
    val ctaBorderRadius  by CheckoutDetailsHandler.ctaBorderRadiusFlow.collectAsStateWithLifecycle()
    val buttonColor      by CheckoutDetailsHandler.buttonColorFlow.collectAsStateWithLifecycle()
    val buttonTextColor  by CheckoutDetailsHandler.buttonTextColorFlow.collectAsStateWithLifecycle()
    val focusedBorder    by CheckoutDetailsHandler.focusedBorderColorFlow.collectAsStateWithLifecycle()
    val unfocusedBorder  by CheckoutDetailsHandler.unfocusedBorderColorFlow.collectAsStateWithLifecycle()
    val currencyFlow   by CheckoutDetailsHandler.currencyFlow.collectAsStateWithLifecycle()
    val (_, currencyCode) = currencyFlow
    val amount           by CheckoutDetailsHandler.amountFlow.collectAsStateWithLifecycle()
    val showQROnLoad = CheckoutDetailsHandler.showQROnLoadFlow.collectAsStateWithLifecycle()
    val showCancelModal = remember {
        mutableStateOf(false)
    }

    val buttons = paymentMethodList.filter { it.isExpressButton }
    val requested = paymentMethodList.distinct().ifEmpty { listOf(PaymentMethodTab.UPI) }

    // The tab the shopper tapped, null until they tap one
    val tappedTab = remember {
        mutableStateOf<PaymentMethodTab?>(null)
    }

    val canPay by viewModel.isPayable.collectAsState()
    val isTestEnv = CheckoutDetailsHandler.isTestEnvFlow.collectAsStateWithLifecycle()

    LaunchedEffect(canPay) { handler?.setPayable(canPay) }

    // merchant → SDK: route their button tap to the real payment call
    DisposableEffect(handler) {
        handler?.onSubmit = { viewModel.submitSelectedInstrument() }
        onDispose { handler?.onSubmit = null }
    }

    BackHandler {
        viewModel.deliverPaymentResult()
    }


    // ── Bottom sheet states ────────────────────────────────────────────────
    val webViewSheetState  = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val upiTimerSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val session = (screenState as? UiState.Success<MainScreenModel>)?.data
    val tabs = if (session == null) emptyList()
    else visibleTabs(requested, { session.offers(it) }, viewModel.unavailableButtons.value)
    val currentTab = tappedTab.value?.takeIf { it in tabs } ?: tabs.firstOrNull()

    // Loads the list for the tab on screen, including the first one
    LaunchedEffect(currentTab) {
        if (currentTab == PaymentMethodTab.WALLET ||
            currentTab == PaymentMethodTab.NETBANKING ||
            currentTab == PaymentMethodTab.BUYNOWPAYLATER
        ) {
            viewModel.loadBanksList(currentTab.name)
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        when (screenState) {
            is UiState.Error -> {
                val message = (screenState as UiState.Error).message
                Text(stringResource(Res.string.something_went_wrong))
                LaunchedEffect(message) {
                    viewModel.callUiAnalytics(
                        event      = AnalyticsEvents.SDK_CRASH.value,
                        screenName = "BoxPayElements",
                        message    = "BoxPay elements not loaded $message",
                    )
                }
            }
            UiState.Loading ->  ShimmerView(modifier = Modifier.wrapContentHeight().fillMaxWidth().padding(horizontal = 16.dp))
            is UiState.Success -> {
                val response = (screenState as UiState.Success).data
                // No early return: the WebView and UPI timer sheets below must stay composed while loading
                if (boxPayAnimationVisible) {
                    ShowLoadingComponent(Modifier.fillMaxWidth().wrapContentHeight())
                } else if (currentTab != null) ElementsContent(
                    viewModel        = viewModel,
                    availableMethods = tabs,
                    isMethodEnabled  = { response.offers(it) },
                    upiMethodFlags   = response.methodFlags,
                    selectedMethod   = currentTab,
                    savedUpiList     = viewModel.upiRecommendedList.value,
                    savedCardsList = viewModel.cardsRecommendedList.value,
                    isBoxPayProceedButtonVisible = isBoxPayProceedButtonVisible,
                    handler = handler,
                    uiConfig = ElementsUiConfig(
                        ctaBorderRadius      = ctaBorderRadius,
                        buttonColor          = buttonColor,
                        buttonTextColor      = buttonTextColor,
                        focusedBorderColor   = focusedBorder,
                        unfocusedBorderColor = unfocusedBorder,
                        currencySymbol       = currencyCode,
                        amount               = amount,
                    ),

                    qrState = QrState(
                        showQROnLoad = showQROnLoad.value,
                        isQRLoaded   = viewModel.isQRLoaded.value,
                        qrImage      = viewModel.qrImage.value,
                        qrTimer      = viewModel.qrTimer.value,
                    ),

                    shopperToken = shopperToken,

                    onMethodSelected = { method ->
                        // Tapping the open tab again must not throw away a QR being paid
                        if (method != currentTab) viewModel.removeQRFromView()
                        tappedTab.value = method
                    },

                    stopFetchStatusPolling = { viewModel.stopFetchStatusPolling() },
                    onQrExpired            = { viewModel.onUpiWindowEnded() },
                    postUPIQrRequest       = { type -> viewModel.postUPIQrRequest(type) },
                    postUpiCollectRequest  = { shopperVpa, type, instrumentRef, saveInstrument ->
                        viewModel.postUpiCollectRequest(
                            shopperVpa     = shopperVpa,
                            type           = type,
                            instrumentRef  = instrumentRef,
                            saveInstrument = saveInstrument,
                        )
                    },
                    postUpiIntentRequest   = { selectedIntent, type ->
                        viewModel.postUpiIntentRequest(selectedIntent = selectedIntent, type = type)
                    },
                    onProceedCardRequest   = {
                        val surchargeList = viewModel.resolveSurchargeList( "card", viewModel.cardSelectedNetwork.value, viewModel.cardSelectedSpecification.value)
                        viewModel.postCardRequest(it, surchargeList) },
                ) else Text(
                    text       = stringResource(Res.string.no_selected_method_for_token),
                    fontFamily = LocalSDKFonts.current.primary,
                    color      = LocalSDKColors.current.textPrimary,
                    modifier   = Modifier.fillMaxWidth().padding(16.dp),
                )
            }
        }

        // Its own slot, outside the loading switch: the Google Pay launcher and Revolut callback must outlive the loader
        if (buttons.isNotEmpty() && session != null) {
            ElementsExpressCheckout(
                viewModel      = viewModel,
                response       = session,
                buttons        = buttons,
                selected       = currentTab,
                isTestEnv      = isTestEnv.value,
                showButtons    = !boxPayAnimationVisible,
            )
        }
    }

    // ── WebView bottom sheet ───────────────────────────────────────
    // showWebView drives visibility — handler sets/clears it
    if (showWebView) {
        ModalBottomSheet(
            onDismissRequest   = {
                viewModel.setWebViewScreen(false)
                viewModel.callFetchStatus("")
            },
            sheetState         = webViewSheetState,
            dragHandle         = null,       // full height, no handle needed
            containerColor     = LocalSDKColors.current.background,
            modifier           = Modifier.fillMaxSize(),
        ) {
            WebViewScreen(
                url = viewModel.url.value,
                html = viewModel.htmlString.value,
                onBackPress = {result ->
                    viewModel.callFetchStatus(result ?: "")
                    viewModel.setWebViewScreen(false)
                }
            )
        }
    }
    if (viewModel.showNativeOtpBottomSheet.value) {
        NativeOTPBottomSheet(
            sheetState = rememberModalBottomSheetState(
                skipPartiallyExpanded = true,
                confirmValueChange = { targetValue -> targetValue != SheetValue.Hidden }
            ),
            onClickCancel = {
                showCancelModal.value = true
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
            },
            minOtpField = viewModel.minOtpLength.value,
            maxOtpField = viewModel.maxOtpLength.value,
            isOtpInvalid = viewModel.isNativeOtpInvalid.value,
            isLoading = viewModel.isNativeOtpLoading.value,
            onPageTimerExpired = {
                showCancelModal.value = false
                viewModel.showNativeOtpBottomSheet.value = false
                viewModel.nativeOtpPageExpired()
            },
            issuerBankName = viewModel.cardIssuerDetails.value,
            cardLast4 = viewModel.cardLast4.value
        )
    }

    if(viewModel.showExpiredNativeOtpBottomSheet.value) {
        NativeOtpExpiredBottomSheet(
            sheetState = rememberModalBottomSheetState(),
            onClick = {
                viewModel.showExpiredNativeOtpBottomSheet.value = false
            }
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

    if (viewModel.showCvvInfo.value) {
        CvvInfoBottomSheet(
            onClick = {
                viewModel.showCvvInfo.value = !viewModel.showCvvInfo.value
            },
            buttonColor = buttonColor,
            buttonTextColor = buttonTextColor,
            borderRadius = ctaBorderRadius
        )
    }

    if (viewModel.showKnowMoreDialog.value) {
        KnowMoreBottomSheet(
            buttonTextColor = buttonTextColor,
            buttonColor = buttonColor,
            ctaBorderRadius = ctaBorderRadius,
            onDismiss = {
                viewModel.showKnowMoreDialog.value = false
            }
        )
    }

    // ── UpiTimer bottom sheet ──────────────────────────────────────
    if (viewModel.proceedToTimer.value) {
        ModalBottomSheet(
            onDismissRequest   = {
                viewModel.onUPITimerBottomSheetDismissed()
            },
            sheetState         = upiTimerSheetState,
            dragHandle         = null,
            containerColor     = LocalSDKColors.current.background,
            modifier           = Modifier.fillMaxSize(),
        ) {
            UpiTimerScreen(
                shopperVpa  = viewModel.upiId.value,
                onBackPress = {
                    viewModel.onUPITimerBottomSheetDismissed()
                },
                buttonColor = buttonColor,
                buttonTextColor = buttonTextColor,
                onTimerExpired = { viewModel.onUpiWindowEnded() }
            )
        }
    }
}

/** Whether the checkout token enables [tab]. */
internal fun MainScreenModel.offers(tab: PaymentMethodTab): Boolean =
    when (tab) {
        PaymentMethodTab.UPI -> methodFlags.isUPIVisible || methodFlags.isUPIOtmVisible
        PaymentMethodTab.CARDS -> methodFlags.isCardsVisible
        PaymentMethodTab.WALLET -> walletPaymentMethod.withoutBrands(EXPRESS_WALLET_BRANDS).isNotEmpty()
        PaymentMethodTab.NETBANKING -> methodFlags.isNetBankingVisible
        PaymentMethodTab.BUYNOWPAYLATER -> bnplPaymentMethod.isNotEmpty()
        PaymentMethodTab.EMI -> methodFlags.isEMIVisible
        PaymentMethodTab.GOOGLEPAY -> methodFlags.isGooglePayVisible
        PaymentMethodTab.APPLEPAY -> methodFlags.isApplePayVisible
        PaymentMethodTab.REVOLUTPAY -> methodFlags.isRevolutPayVisible
        PaymentMethodTab.AFFIRM -> methodFlags.isAffirmPayVisible
        PaymentMethodTab.PAYNOW, PaymentMethodTab.PIX -> methodFlags.additionalMethodFor(tab) != null
    }
