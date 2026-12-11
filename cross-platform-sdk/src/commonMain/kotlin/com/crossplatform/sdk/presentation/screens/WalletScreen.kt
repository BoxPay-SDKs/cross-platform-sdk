package com.crossplatform.sdk.presentation.screens

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.crossplatform.sdk.data.handler.CheckoutDetailsHandler
import com.crossplatform.sdk.data.model.AnalyticsEvents
import com.crossplatform.sdk.presentation.BackHandler
import com.crossplatform.sdk.presentation.UiState
import com.crossplatform.sdk.presentation.components.BankComponent
import com.crossplatform.sdk.presentation.components.ShimmerView
import com.crossplatform.sdk.presentation.components.ShowLoadingComponent
import com.crossplatform.sdk.presentation.withoutBrands
import com.crossplatform.sdk.presentation.viewmodel.WalletViewModel
import crossplatformsdk.cross_platform_sdk.generated.resources.Res
import crossplatformsdk.cross_platform_sdk.generated.resources.all_wallets_title
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun WalletScreen(
    onBackPress : () -> Unit,
    isAutoNavigationEnabled : Boolean,
    onExitCheckout : () -> Unit,
    hiddenBrands : Set<String> = emptySet()
) {
    BackHandler(onBack = onBackPress)
    val viewModel : WalletViewModel = koinViewModel()
    val focusedTextInputBorderColor = CheckoutDetailsHandler.focusedBorderColorFlow.collectAsStateWithLifecycle()
    val unfocusedTextInputBorderColor = CheckoutDetailsHandler.unfocusedBorderColorFlow.collectAsStateWithLifecycle()
    val buttonTextColor = CheckoutDetailsHandler.buttonTextColorFlow.collectAsStateWithLifecycle()
    val buttonColor = CheckoutDetailsHandler.buttonColorFlow.collectAsStateWithLifecycle()
    val currencyFlow = CheckoutDetailsHandler.currencyFlow.collectAsStateWithLifecycle()
    val surchargeList = CheckoutDetailsHandler.surchargeDetailsFlow.value
    val (_, currencyCode) = currencyFlow.value
    val amount = CheckoutDetailsHandler.amountFlow.collectAsStateWithLifecycle()
    val ctaBorderRadius = CheckoutDetailsHandler.ctaBorderRadiusFlow.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val appliedSurchargeAmount = remember {
        mutableStateOf(0.0)
    }
    val baseAmount = amount.value
    val isBoxPayAnimationVisible by viewModel.isBoxPayAnimationVisible.collectAsStateWithLifecycle()
    val showWebView by viewModel.showWebview.collectAsStateWithLifecycle()
    val selectedInstrumentId = remember {
        mutableStateOf("")
    }

    LaunchedEffect(isAutoNavigationEnabled) {
        if(isAutoNavigationEnabled) {
            onExitCheckout()
        }
    }

    when(uiState) {
        is UiState.Error -> {
            val message = (uiState as UiState.Error).message
            Text("Welcome to error screen $message")
            LaunchedEffect(message) {
                viewModel.callUiAnalytics(
                    event      = AnalyticsEvents.SDK_CRASH.value,
                    screenName = "Wallet Screen ",
                    message    = "Wallet screen not loaded $message",
                )
            }
        }
        UiState.Loading -> {
            ShimmerView(modifier = Modifier.fillMaxSize())
        }
        is UiState.Success -> {
            val list = (uiState as UiState.Success).data.withoutBrands(hiddenBrands)
            BankComponent(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                list = list,
                buttonColor = buttonColor.value,
                buttonTextColor = buttonTextColor.value,
                unfocusedTextInputBorderColor = unfocusedTextInputBorderColor.value,
                focusedTextInputBorderColor = focusedTextInputBorderColor.value,
                selectedInstrumentId = selectedInstrumentId.value,
                onClickRadio = { id, name ->
                    selectedInstrumentId.value = id

                    val surchargeAmount = surchargeList.find {
                        it.network.replace(" ", "").equals(name.replace(" ", ""), ignoreCase = true)
                    }?.amount ?: 0.0

                    // remove previously applied surcharge, then add the new one
                    appliedSurchargeAmount.value = surchargeAmount

                    CheckoutDetailsHandler.setAmount(amount = baseAmount + surchargeAmount)

                    viewModel.callUiAnalytics(
                        event = AnalyticsEvents.PAYMENT_CATEGORY_SELECTED.value,
                        screenName = "Wallet Screen",
                        message = "payment category selected"
                    )
                },
                searchQuery = viewModel.searchQuery.value,
                onSetSearchQuery = {
                    viewModel.onSearch(it)
                },
                onProceedForward = {displayValue, instrumentValue , type->
                    val surchargeList = viewModel.resolveSurchargeList( type, displayValue)
                    viewModel.postWalletRequest(instrumentValue, surchargeList)
                },
                amount = amount.value,
                currencySymbol = currencyCode,
                ctaBorderRadius = ctaBorderRadius.value,
                title = stringResource(Res.string.all_wallets_title),
                surchargeList = CheckoutDetailsHandler.surchargeDetailsFlow.value
            )
        }
    }
    if(isBoxPayAnimationVisible) {
        ShowLoadingComponent(Modifier.fillMaxSize())
    }

    if(showWebView) {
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