package com.crossplatform.sdk.presentation.navigation

import com.crossplatform.sdk.presentation.LocalTranslucentHost
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.Alignment
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import com.crossplatform.sdk.presentation.methodSurchargeFee
import com.crossplatform.sdk.presentation.isTabletDevice
import com.crossplatform.sdk.presentation.payableAmount
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.CancellationException
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.crossplatform.sdk.data.handler.CheckoutDetailsHandler
import com.crossplatform.sdk.data.handler.CommonSDKDismissHandler
import com.crossplatform.sdk.data.handler.SDKPaymentResponseHandler
import com.crossplatform.sdk.data.model.AnalyticsEvents
import com.crossplatform.sdk.data.model.SDKPaymentResponse
import com.crossplatform.sdk.domain.model.FailureOutcome
import com.crossplatform.sdk.presentation.BackHandler
import com.crossplatform.sdk.presentation.buildAddressAndUserDetailsString
import com.crossplatform.sdk.presentation.components.CheckoutLimitReached
import com.crossplatform.sdk.presentation.components.ExitCheckoutConfirmation
import com.crossplatform.sdk.presentation.components.CardRetryLimitReached
import com.crossplatform.sdk.presentation.components.PaymentFailed
import com.crossplatform.sdk.presentation.components.PaymentMaxRetryReached
import com.crossplatform.sdk.presentation.components.PaymentRetryBottomSheet
import com.crossplatform.sdk.presentation.components.PaymentSuccessful
import com.crossplatform.sdk.presentation.components.SessionExpire
import com.crossplatform.sdk.presentation.components.SwipeToPayComponent
import com.crossplatform.sdk.presentation.components.TopBar
import com.crossplatform.sdk.presentation.screens.AddressScreen
import com.crossplatform.sdk.presentation.screens.BNPLScreen
import com.crossplatform.sdk.presentation.screens.CardScreen
import com.crossplatform.sdk.presentation.screens.EMIScreen
import com.crossplatform.sdk.presentation.screens.InstantOfferScreen
import com.crossplatform.sdk.presentation.screens.MainScreen
import com.crossplatform.sdk.presentation.screens.NetBankingScreen
import com.crossplatform.sdk.presentation.screens.PayNowScreen
import com.crossplatform.sdk.presentation.screens.SavedAddressScreen
import com.crossplatform.sdk.presentation.screens.ScreenBackInterceptor
import com.crossplatform.sdk.presentation.screens.UpiTimerScreen
import com.crossplatform.sdk.presentation.screens.WalletScreen
import com.crossplatform.sdk.presentation.theme.LocalSDKColors
import com.crossplatform.sdk.presentation.viewmodel.MainScreenViewModel
import crossplatformsdk.cross_platform_sdk.generated.resources.Res
import crossplatformsdk.cross_platform_sdk.generated.resources.add_address_title
import crossplatformsdk.cross_platform_sdk.generated.resources.add_personal_details_title
import crossplatformsdk.cross_platform_sdk.generated.resources.edit_address_title
import crossplatformsdk.cross_platform_sdk.generated.resources.edit_personal_details_title
import crossplatformsdk.cross_platform_sdk.generated.resources.pay_now_title
import crossplatformsdk.cross_platform_sdk.generated.resources.pay_via_card_title
import crossplatformsdk.cross_platform_sdk.generated.resources.payment_details
import crossplatformsdk.cross_platform_sdk.generated.resources.select_bank_title
import crossplatformsdk.cross_platform_sdk.generated.resources.select_bnpl_title
import crossplatformsdk.cross_platform_sdk.generated.resources.select_wallet_title
import crossplatformsdk.cross_platform_sdk.generated.resources.your_addresses_title
import io.ktor.http.decodeURLPart
import io.ktor.http.encodeURLParameter
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppNavHost(
    selectedLanguage : String,
    onLanguageChange : (String) -> Unit
) {
    val shopperDetails by CheckoutDetailsHandler.shopperFieldsConfigFlow.collectAsStateWithLifecycle()
    val isShippingAddressEnabled = shopperDetails.isShippingAddressEnabled
    val isShippingAddressEditable = shopperDetails.isShippingAddressEditable
    val isFullNameEnabled = shopperDetails.isFullNameEnabled
    val isFullNameEditable = shopperDetails.isFullNameEditable
    val isEmailEnabled = shopperDetails.isEmailEnabled
    val isEmailEditable = shopperDetails.isEmailEditable
    val isPhoneEnabled = shopperDetails.isPhoneEnabled
    val isPhoneEditable = shopperDetails.isPhoneEditable
    val currencyFlow = CheckoutDetailsHandler.currencyFlow.collectAsStateWithLifecycle()
    val (_, currencyCode) = currencyFlow.value
    val isWebViewVisible = CheckoutDetailsHandler.isWebViewVisibleFlow.collectAsStateWithLifecycle()
    val surchargeDetails = CheckoutDetailsHandler.surchargeDetailsFlow.collectAsStateWithLifecycle()
    val amountBeforeSurcharge = CheckoutDetailsHandler.amountBeforeSurchargeFlow.collectAsStateWithLifecycle()
    val discountAmount = CheckoutDetailsHandler.discountAmountFlow.collectAsStateWithLifecycle()
    val amount = CheckoutDetailsHandler.amountFlow.collectAsStateWithLifecycle()
    val buttonColor = CheckoutDetailsHandler.buttonColorFlow.collectAsStateWithLifecycle()
    val buttonTextColor = CheckoutDetailsHandler.buttonTextColorFlow.collectAsStateWithLifecycle()
    val ctaBorderRadius = CheckoutDetailsHandler.ctaBorderRadiusFlow.collectAsStateWithLifecycle()
    val isPaymentFailed = CheckoutDetailsHandler.isPaymentFailedFlow.collectAsStateWithLifecycle()
    val showAutoRetryDropDown = CheckoutDetailsHandler.showRetryBottomDownFlow.collectAsStateWithLifecycle()
    val isPaymentSuccessful = CheckoutDetailsHandler.isPaymentSuccessfulFlow.collectAsStateWithLifecycle()
    val isSessionExpired = CheckoutDetailsHandler.isSessionExpiredFlow.collectAsStateWithLifecycle()
    val successDetails = CheckoutDetailsHandler.successfulTimestampFlow.collectAsStateWithLifecycle()
    val proceedAutoRetryPayment = CheckoutDetailsHandler.proceedAutoRetryFunctionFlow.collectAsStateWithLifecycle()
    val isPaymentMaxAttemptsReached = CheckoutDetailsHandler.isPaymentMaxAttemptsReachedFlow.collectAsStateWithLifecycle()
    val isCardRetryLimitReached = CheckoutDetailsHandler.isCardRetryLimitReachedFlow.collectAsStateWithLifecycle()
    val isCheckoutLimitReached = CheckoutDetailsHandler.isCheckoutLimitReachedFlow.collectAsStateWithLifecycle()
    val availableRetryMethods = CheckoutDetailsHandler.availableMethodsListFlow.collectAsStateWithLifecycle()
    val (successTimeStamp , selectedPaymentMethod) = successDetails.value

    val showExitCheckoutConfirmation = remember { mutableStateOf(false) }

    val navController = rememberNavController()
    val viewModel: MainScreenViewModel = koinViewModel()
    var showSwipeToPay by rememberSaveable { mutableStateOf(false) }
    val translucentHost = LocalTranslucentHost.current
    // False while only the merchant app and Swipe to Pay should be seen
    var isCheckoutRevealed by rememberSaveable { mutableStateOf(false) }
    val isCheckoutHidden = translucentHost && !isCheckoutRevealed


    // Track current route to set the correct screen title
    val currentEntry by navController.currentBackStackEntryAsState()
    val currentRoute = currentEntry?.destination?.route
    val isNewAddress =
        currentEntry?.arguments?.getBoolean("isNewAddress") ?: false

    val failedSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val autoRetrySheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val successSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val paymentMaxAttemptSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val checkoutMaxAttemptSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val cardRetryLimitSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope            = rememberCoroutineScope()

    fun hideFailedSheet() {
        CheckoutDetailsHandler.setSessionFailed()
        scope.launch {
            failedSheetState.hide()
        }
    }

    fun hidePaymentMaxRetrySheet() {
        CheckoutDetailsHandler.setIsPaymentMaxAttemptsReached()
        scope.launch {
            paymentMaxAttemptSheetState.hide()
        }
    }

    fun hideCardRetryLimitSheet() {
        CheckoutDetailsHandler.setIsCardRetryLimitReached(false)
        scope.launch {
            cardRetryLimitSheetState.hide()
        }
    }

    fun hideAutoRetrySheet() {
        CheckoutDetailsHandler.hideAutoRetryDropDown()
        scope.launch {
            autoRetrySheetState.hide()
        }
    }

    fun callSDKPaymentResponse() {
        showExitCheckoutConfirmation.value = false

        // ✅ Capture data BEFORE resetting
        val (status, transactionId) = CheckoutDetailsHandler.transactionFlow.value
        val inquiryToken = CheckoutDetailsHandler.inquiryTokenFlow.value

        // ✅ Reset first so UI clears immediately
        CommonSDKDismissHandler.releaseSession()

        // ✅ Notify after reset
        SDKPaymentResponseHandler.notifyResult(
            result = SDKPaymentResponse(
                status = status,
                transactionId = transactionId,
                inquiryToken = inquiryToken
            )
        )

        CommonSDKDismissHandler.notifyToCloseSDK()
    }

    fun dismissSwipeToPay() {
        showSwipeToPay = false
        // Closing the sheet over the merchant app leaves the checkout altogether
        if (isCheckoutHidden) callSDKPaymentResponse()
    }

    val baseRoute = currentRoute?.substringBefore("/{")

    // Leaving the main screen without ever offering Swipe to Pay has to show the checkout.
    // Auto navigation behind an open sheet must not.
    LaunchedEffect(baseRoute) {
        if (baseRoute != null && baseRoute != Routes.MainScreen.route && !viewModel.isSwipeToPayVisible.value) {
            isCheckoutRevealed = true
        }
    }

    val routeTitle = when (baseRoute) {
        Routes.MainScreen.route    -> stringResource(Res.string.payment_details)
        Routes.AddressScreen.route -> {
            when {
                isShippingAddressEnabled && isNewAddress   -> stringResource(Res.string.add_address_title)
                isShippingAddressEnabled && !isNewAddress  -> stringResource(Res.string.edit_address_title)
                !isShippingAddressEnabled && isNewAddress  -> stringResource(Res.string.add_personal_details_title)
                else -> stringResource(Res.string.edit_personal_details_title)
            }
        }
        Routes.CardScreen.route -> stringResource(Res.string.pay_via_card_title)
        Routes.NetBankingScreen.route  -> stringResource(Res.string.select_bank_title)
        Routes.WalletScreen.route -> stringResource(Res.string.select_wallet_title)
        Routes.SavedAddressScreen.route -> stringResource(Res.string.your_addresses_title)
        Routes.BNPLScreen.route -> stringResource(Res.string.select_bnpl_title)
        Routes.PayNowScreen.route -> stringResource(Res.string.pay_now_title)
        else -> stringResource(Res.string.payment_details)
    }

    val screenTitle = ScreenBackInterceptor.currentTitle?.invoke() ?: routeTitle

    val selectedOfferCode = remember {
        mutableStateOf("")
    }

    Column (
        modifier = Modifier
            .fillMaxSize()
            .alpha(if (isCheckoutHidden) 0f else 1f)
            .background(LocalSDKColors.current.background)
    ) {
        BackHandler {
            callSDKPaymentResponse()
        }
        if(!viewModel.isLoadingSession.value && !isWebViewVisible.value) {
            TopBar(
                showDesc   = true,
                text       = screenTitle,             // changes per screen
                onBackPress = {
                    if (ScreenBackInterceptor.onBack?.invoke() == true) {
                        // handled in EMI screen
                    } else {
                        val popped = navController.popBackStack()
                        if (!popped || (isNewAddress && baseRoute == Routes.AddressScreen.route)) {
                            showExitCheckoutConfirmation.value = true
                        } else {
                            if (!surchargeDetails.value.isEmpty()) {
                                CheckoutDetailsHandler.setAmount(amountBeforeSurcharge.value)
                            }
                        }
                    }
                },    // from API via ViewModel
                sessionSeconds = viewModel.sessionSeconds.value,
                onLanguageChange = onLanguageChange,
                selectedLanguageCode = selectedLanguage
            )
        }
        NavHost(
            navController = navController,
            startDestination = Routes.MainScreen.route
        ) {
            composable(Routes.MainScreen.route) {
                MainScreen(
                    viewModel = viewModel,
                    onProceedCardScreen = { isAutoNavigationEnabled ->
                        navController.navigate("${Routes.CardScreen.route}/$isAutoNavigationEnabled")
                    },
                    onProceedEMIScreen = { isAutoNavigationEnabled ->
                        navController.navigate("${Routes.EMIScreen.route}/$isAutoNavigationEnabled")
                    },
                    onProceedAddressScreen = {isNewAddress ->
                        navController.navigate("${Routes.AddressScreen.route}/${isNewAddress}")
                    },
                    onProceedSavedAddressScreen = {
                        navController.navigate(Routes.SavedAddressScreen.route)
                    },
                    onProceedNetBankingScreen = { isAutoNavigationEnabled ->
                        navController.navigate("${Routes.NetBankingScreen.route}/$isAutoNavigationEnabled")
                    },
                    onProceedWalletScreen = { isAutoNavigationEnabled ->
                        navController.navigate("${Routes.WalletScreen.route}/$isAutoNavigationEnabled")
                    },
                    onProceedBNPLScreen = { isAutoNavigationEnabled ->
                        navController.navigate("${Routes.BNPLScreen.route}/$isAutoNavigationEnabled")
                    },
                    onProceedUPITimerScreen = { shopperVpa ->
                        navController.navigate("${Routes.UpiTimerScreen.route}/$shopperVpa")
                    },
                    onShowSwipeToPay = {
                        showSwipeToPay = true
                    },
                    onSwipeToPayNotShown = {
                        isCheckoutRevealed = true
                    },
                    selectedOfferCode = selectedOfferCode.value,
                    onSetSelectedOfferCode = {
                        selectedOfferCode.value = it
                    },
                    onProceedInstantOfferScreen = {
                        navController.navigate(Routes.InstantOfferScreen.route)
                    },
                    onProceedPayNowScreen = {instrumentRef ->
                        val encodedInstrumentRef =
                            instrumentRef.encodeURLParameter()
                        navController.navigate("${Routes.PayNowScreen.route}/$encodedInstrumentRef")
                    }
                )
            }

            composable(
                route = "${Routes.UpiTimerScreen.route}/{shopperVpa}",
                arguments = listOf(navArgument("shopperVpa") { type = NavType.StringType })
            ) { backStackEntry ->
                val shopperVpa = backStackEntry.arguments?.getString("shopperVpa") ?: ""
                UpiTimerScreen(
                    shopperVpa  = shopperVpa,
                    onBackPress = {
                        navController.popBackStack()
                    },
                    buttonColor = buttonColor.value,
                    buttonTextColor = buttonTextColor.value,
                    onTimerExpired = { viewModel.onUpiWindowEnded() }
                )
            }

            composable(
                route = "${Routes.CardScreen.route}/{isAutoNavigationEnabled}",
                arguments = listOf(navArgument("isAutoNavigationEnabled") { type = NavType.BoolType })
            ) { backStackEntry ->
                val isAutoNavigationEnabled = backStackEntry.arguments?.getBoolean("isAutoNavigationEnabled") ?: false
                CardScreen(
                    onBackPress = {
                        if(!surchargeDetails.value.isEmpty()) {
                            CheckoutDetailsHandler.setAmount(amountBeforeSurcharge.value)
                        }
                        navController.popBackStack()
                    },
                    isAutoNavigationEnabled = isAutoNavigationEnabled,
                    onExitCheckout = {
                        showExitCheckoutConfirmation.value = true
                    }
                )
            }

            composable(
                route = "${Routes.EMIScreen.route}/{isAutoNavigationEnabled}",
                arguments = listOf(navArgument("isAutoNavigationEnabled") { type = NavType.BoolType })
            ) { backStackEntry ->
                val isAutoNavigationEnabled = backStackEntry.arguments?.getBoolean("isAutoNavigationEnabled") ?: false
                EMIScreen(
                    onBackPress = {
                        if(!surchargeDetails.value.isEmpty()) {
                            CheckoutDetailsHandler.setAmount(amountBeforeSurcharge.value)
                        }
                        navController.popBackStack()
                    },
                    isAutoNavigationEnabled = isAutoNavigationEnabled,
                    onExitCheckout = {
                        showExitCheckoutConfirmation.value = true
                    }
                )
            }

            composable(
                route = "${Routes.AddressScreen.route}/{isNewAddress}",
                arguments = listOf(navArgument("isNewAddress") { type = NavType.BoolType })
            ) {_ ->
                AddressScreen(
                    onAddressSaved = {
                        viewModel.callUiAnalytics(
                            event = AnalyticsEvents.ADDRESS_UPDATED.value,
                            screenName = "App nav host",
                            message = "Address Updated successfully"
                        )
                        navController.popBackStack(Routes.MainScreen.route, inclusive = false)
                    },
                    onBackPress = {
                        navController.popBackStack()
                    },
                    isEmailEnabled = isEmailEnabled,
                    isFullNameEnabled = isFullNameEnabled,
                    isPhoneEnabled = isPhoneEditable,
                    isShippingEnabled = isShippingAddressEnabled
                )
            }

            composable(Routes.SavedAddressScreen.route) {
                SavedAddressScreen(
                    onBackPress = {
                        navController.popBackStack()
                    },
                    buttonColor = buttonColor.value,
                    onProceedAddNewAddress = {
                        navController.navigate("${Routes.AddressScreen.route}/true")
                    },
                    onClickSelectAddress = {
                        navController.navigate("${Routes.AddressScreen.route}/false")
                    }
                )
            }

            composable(
                route = "${Routes.BNPLScreen.route}/{isAutoNavigationEnabled}",
                arguments = listOf(navArgument("isAutoNavigationEnabled") { type = NavType.BoolType })
            ) { backStackEntry ->
                val isAutoNavigationEnabled = backStackEntry.arguments?.getBoolean("isAutoNavigationEnabled") ?: false
                BNPLScreen(
                    hiddenBrands = if (isAutoNavigationEnabled) emptySet() else viewModel.expressBnplBrands.value,
                    onBackPress = {
                        if(!surchargeDetails.value.isEmpty()) {
                            CheckoutDetailsHandler.setAmount(amountBeforeSurcharge.value)
                        }
                        navController.popBackStack()
                    },
                    isAutoNavigationEnabled = isAutoNavigationEnabled,
                    onExitCheckout = {
                        showExitCheckoutConfirmation.value = true
                    }
                )
            }

            composable(
                route = "${Routes.NetBankingScreen.route}/{isAutoNavigationEnabled}",
                arguments = listOf(navArgument("isAutoNavigationEnabled") { type = NavType.BoolType })
            ) { backStackEntry ->
                val isAutoNavigationEnabled = backStackEntry.arguments?.getBoolean("isAutoNavigationEnabled") ?: false
                NetBankingScreen(
                    onBackPress = {
                        if(!surchargeDetails.value.isEmpty()) {
                            CheckoutDetailsHandler.setAmount(amountBeforeSurcharge.value)
                        }
                        navController.popBackStack()
                    },
                    isAutoNavigationEnabled = isAutoNavigationEnabled,
                    onExitCheckout = {
                        showExitCheckoutConfirmation.value = true
                    }
                )
            }

            composable(
                route = "${Routes.WalletScreen.route}/{isAutoNavigationEnabled}",
                arguments = listOf(navArgument("isAutoNavigationEnabled") { type = NavType.BoolType })
            ) { backStackEntry ->
                val isAutoNavigationEnabled = backStackEntry.arguments?.getBoolean("isAutoNavigationEnabled") ?: false
                WalletScreen(
                    // Auto navigation skips the express buttons, so the list has to keep every wallet
                    hiddenBrands = if (isAutoNavigationEnabled) emptySet() else viewModel.expressWalletBrands.value,
                    onBackPress = {
                        if(!surchargeDetails.value.isEmpty()) {
                            CheckoutDetailsHandler.setAmount(amountBeforeSurcharge.value)
                        }
                        navController.popBackStack()
                    },
                    isAutoNavigationEnabled = isAutoNavigationEnabled,
                    onExitCheckout = {
                        showExitCheckoutConfirmation.value = true
                    }
                )
            }

            composable(
                route = Routes.InstantOfferScreen.route,
            ) {
                // Offers are worked out without any method's surcharge
                val offerBaseAmount = payableAmount(
                    amountBeforeSurcharge.value - discountAmount.value,
                    surchargeDetails.value, "", "", isTabletDevice()
                )
                InstantOfferScreen(
                    selectedCode = selectedOfferCode.value,
                    onBackPress = {
                        navController.popBackStack()
                    },
                    onClickRemove = {
                        selectedOfferCode.value = ""
                        viewModel.removeOffer(discountAmount.value, offerBaseAmount)
                        navController.popBackStack()
                    },
                    onClickApply = {
                        selectedOfferCode.value = it
                        viewModel.applyOffer(it, offerBaseAmount + discountAmount.value)
                        navController.popBackStack()
                    }
                )
            }

            composable(
                route = "${Routes.PayNowScreen.route}/{instrumentRef}",
                arguments = listOf(navArgument("instrumentRef") { type = NavType.StringType })
            ) {backStackEntry ->
                val instrumentRefEncoded = backStackEntry.arguments?.getString("instrumentRef") ?: ""
                val instrumentRef =
                    instrumentRefEncoded.decodeURLPart()

                PayNowScreen(
                    onBackPress = {
                        navController.popBackStack()
                    },
                    instrumentRef = instrumentRef
                )
            }
        }
    }
    LaunchedEffect(showSwipeToPay) {
        viewModel.isSwipeToPaySheetOpen.value = showSwipeToPay
    }
    // Dims the merchant app, and blocks the hidden checkout, until the sheet is up
    if (isCheckoutHidden && !showSwipeToPay) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.32f))
                .clickable(interactionSource = null, indication = null) {},
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = Color.White)
        }
    }
    if(showSwipeToPay && viewModel.recommendedList.value.isNotEmpty()) {
        val firstInstrument = viewModel.recommendedList.value[0]
        // Swipe to Pay shows the surcharge of its own instrument, not of whatever is open behind it
        val isUpiInstrument = firstInstrument.type.equals("upi", true)
        val swipeAmount = payableAmount(
            amountBeforeSurcharge.value - discountAmount.value,
            surchargeDetails.value,
            method = if (isUpiInstrument) "upi" else "card",
            network = if (isUpiInstrument) "Collect" else firstInstrument.brand,
            isTablet = isTabletDevice()
        )
        val swipeSurchargeFee = methodSurchargeFee(
            surchargeDetails.value,
            method = if (isUpiInstrument) "upi" else "card",
            network = if (isUpiInstrument) "Collect" else firstInstrument.brand,
            isTablet = isTabletDevice()
        )
        // Keep the header total in step with the sheet's Pay amount
        LaunchedEffect(swipeAmount, amount.value) {
            CheckoutDetailsHandler.setAmount(swipeAmount)
        }
        ModalBottomSheet(
            onDismissRequest = {
                dismissSwipeToPay()
            },
            // One back press or outside tap closes it, with no half-height step
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            dragHandle       = null,
            containerColor   = LocalSDKColors.current.surface,
            shape            = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
        ) {
            SwipeToPayComponent(
                buttonColor = buttonColor.value,
                buttonTextColor = buttonTextColor.value,
                amount = swipeAmount,
                surchargeFee = swipeSurchargeFee,
                currencySymbol = currencyCode,
                lastUsedUpi = firstInstrument.displayValue,
                logoUrl = firstInstrument.imageUrl,
                address = buildAddressAndUserDetailsString(),
                toShowAddress = isShippingAddressEnabled ||
                        isFullNameEnabled ||
                        isEmailEnabled ||
                        isPhoneEnabled,
                toShowPersonal = !isShippingAddressEnabled,
                toShowOnChangeAddressClick = isShippingAddressEditable ||
                        isFullNameEditable ||
                        isEmailEditable ||
                        isPhoneEditable,
                onClose = {
                    dismissSwipeToPay()
                },
                onClickMoreOptions = {
                    // Replace swipe screen with full MainScreen in the same sheet
                    showSwipeToPay = false
                    isCheckoutRevealed = true
                },
                onSwipeComplete = {
                    showSwipeToPay = false
                    isCheckoutRevealed = true
                    // Leave checkout showing the same instrument and amount that was swiped
                    viewModel.openSection.value = "recommended"
                    viewModel.selectedRecommendedInstrumentId.value = firstInstrument.id
                    CheckoutDetailsHandler.setAmount(swipeAmount)
                    if (isUpiInstrument) {
                        val surchargeList = viewModel.resolveSurchargeList("upi", "Collect")
                        viewModel.postUpiCollectRequest(
                            instrumentRef = firstInstrument.instrumentType,
                            type = "upi/collect" ,
                            shopperVpa = firstInstrument.displayValue,
                            surchargeList = surchargeList
                        )
                    } else {
                        viewModel.postSavedCardRequest(
                            instrumentRef = firstInstrument.instrumentType,
                            isSICheckboxChecked = false,
                            isPaidUsingSwipeToPay = true
                        )
                    }
                },
                onClickChangeAddress = {
                    showSwipeToPay = false
                    isCheckoutRevealed = true
                    // Saved addresses are only offered when Checkout Settings asks for an address
                    val hasShopperToken = !CheckoutDetailsHandler.checkoutDetails.shopperToken.isNullOrBlank()
                    navController.navigate(
                        if (isShippingAddressEnabled && hasShopperToken) Routes.SavedAddressScreen.route
                        else "${Routes.AddressScreen.route}/false"
                    )
                }
            )
        }
    }
    if (isSessionExpired.value) {
        viewModel.stopSessionCountDown()
        viewModel.stopFetchStatusPolling()
        viewModel.qrTimer.value = 0
        SessionExpire (
            onClick = {
                viewModel.callUiAnalytics(
                    event = AnalyticsEvents.PAYMENT_RESULT_SCREEN_DISPLAYED.value,
                    screenName = "App nav host",
                    message = "Session expired button clicked"
                )
                CheckoutDetailsHandler.setSessionExpired()
                callSDKPaymentResponse()
            }
        )
    }
    if (isPaymentSuccessful.value) {
        viewModel.stopSessionCountDown()
        viewModel.stopFetchStatusPolling()
        viewModel.qrTimer.value = 0
        PaymentSuccessful (
            sheetState = successSheetState,
            dateNTime = successTimeStamp,
            paymentMethod = selectedPaymentMethod,
            onClick = {
                viewModel.callUiAnalytics(
                    event = AnalyticsEvents.PAYMENT_RESULT_SCREEN_DISPLAYED.value,
                    screenName = "App nav host",
                    message = "Payment successful"
                )
                CheckoutDetailsHandler.setSessionSuccess()
                scope.launch {
                    successSheetState.hide()
                }
                callSDKPaymentResponse()
            }
        )
    }
    // Before showing the failure message, check whether a retry limit has been reached.
    var isFailureCheckDone by remember { mutableStateOf(false) }
    LaunchedEffect(isPaymentFailed.value) {
        isFailureCheckDone = false
        if (!isPaymentFailed.value) return@LaunchedEffect
        val resolved = try {
            viewModel.resolveFailureOutcome()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FailureOutcome.ShowError
        }
        when (val outcome = resolved) {
            FailureOutcome.ShowError -> isFailureCheckDone = true
            FailureOutcome.CheckoutLimitReached -> {
                CheckoutDetailsHandler.setSessionFailed() // toggle the failed state off
                if (!CheckoutDetailsHandler.checkoutDetails.isCheckoutLimitReached) {
                    CheckoutDetailsHandler.setIsCheckoutMaxAttemptsReached()
                }
            }
            is FailureOutcome.PaymentLimitReached -> {
                CheckoutDetailsHandler.setSessionFailed() // toggle the failed state off
                CheckoutDetailsHandler.setRetryAvailableMethods(outcome.availableMethods)
                if (!CheckoutDetailsHandler.checkoutDetails.isPaymentMaxAttemptsReached) {
                    CheckoutDetailsHandler.setIsPaymentMaxAttemptsReached()
                }
            }
        }
    }
    if (isPaymentFailed.value) {
        viewModel.qrTimer.value = 0
    }
    if (isPaymentFailed.value && isFailureCheckDone) {
        PaymentFailed(
            sheetState = failedSheetState,
            onClick = {
                viewModel.callUiAnalytics(
                    event = AnalyticsEvents.PAYMENT_RESULT_SCREEN_DISPLAYED.value,
                    screenName = "App nav host",
                    message = "Payment failed"
                )
                hideFailedSheet()
            },
            onDismiss = {
                viewModel.callUiAnalytics(
                    event = AnalyticsEvents.PAYMENT_RESULT_SCREEN_DISPLAYED.value,
                    screenName = "App nav host",
                    message = "Exit checkout through payment failed modal"
                )
                callSDKPaymentResponse()
            }
        )
    }
    if (showAutoRetryDropDown.value) {
        viewModel.qrTimer.value = 0
        PaymentRetryBottomSheet(
            sheetState = autoRetrySheetState,
            onTimeout = {
                hideAutoRetrySheet()
            },
            buttonColor = buttonColor.value,
            buttonTextColor = buttonTextColor.value,
            onProceedForward = {
                CheckoutDetailsHandler.hideAutoRetryDropDown()
                proceedAutoRetryPayment.value()
            },
            ctaBorderRadius = ctaBorderRadius.value
        )
    }
    if(showExitCheckoutConfirmation.value) {
        ExitCheckoutConfirmation(
            onConfirmExit = {
                callSDKPaymentResponse()
            },
            onStay = {
                showExitCheckoutConfirmation.value = false
            },
            ctaBorderRadius = ctaBorderRadius.value,
            buttonColor = buttonColor.value,
            buttonTextColor = buttonTextColor.value
        )
    }

    if(isPaymentMaxAttemptsReached.value) {
        PaymentMaxRetryReached(
            availableMethods = availableRetryMethods.value,
            sheetState = paymentMaxAttemptSheetState,
            onSelectMethod = {
                hidePaymentMaxRetrySheet()
                when(it.lowercase()) {
                    "upi", "upionetimemandate" -> {
                        val currentRoute = navController.currentDestination?.route
                        if (currentRoute != Routes.MainScreen.route) {
                            navController.popBackStack(Routes.MainScreen.route, inclusive = false)
                        }
                    }
                    "card" -> navController.navigate("${Routes.CardScreen.route}/false") {
                        popUpTo(Routes.MainScreen.route) { inclusive = false }
                    }
                    "wallet" -> navController.navigate("${Routes.WalletScreen.route}/false") {
                        popUpTo(Routes.MainScreen.route) { inclusive = false }
                    }
                    "netbanking" -> navController.navigate("${Routes.NetBankingScreen.route}/false") {
                        popUpTo(Routes.MainScreen.route) { inclusive = false }
                    }
                    "buynowpaylater" -> navController.navigate("${Routes.BNPLScreen.route}/false") {
                        popUpTo(Routes.MainScreen.route) { inclusive = false }
                    }
                    "emi" -> navController.navigate("${Routes.EMIScreen.route}/false") {
                        popUpTo(Routes.MainScreen.route) { inclusive = false }
                    }
                    else -> hidePaymentMaxRetrySheet()
                }
            },
            onDismiss = {
                hidePaymentMaxRetrySheet()
            }
        )
    }

    if(isCardRetryLimitReached.value) {
        CardRetryLimitReached(
            sheetState = cardRetryLimitSheetState,
            onTryAnotherCard = {
                hideCardRetryLimitSheet()
            }
        )
    }

    if(isCheckoutLimitReached.value) {
        CheckoutLimitReached(
            sheetState = checkoutMaxAttemptSheetState,
            onExitCheckout = {
                CheckoutDetailsHandler.setIsCheckoutMaxAttemptsReached()
                scope.launch {
                    checkoutMaxAttemptSheetState.hide()
                }
                callSDKPaymentResponse()
            }
        )
    }
}