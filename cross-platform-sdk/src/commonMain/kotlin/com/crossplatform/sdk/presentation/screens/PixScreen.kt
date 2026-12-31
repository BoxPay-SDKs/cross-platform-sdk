package com.crossplatform.sdk.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.crossplatform.sdk.data.handler.CheckoutDetailsHandler
import com.crossplatform.sdk.domain.model.PayNowUiState
import com.crossplatform.sdk.presentation.BackHandler
import com.crossplatform.sdk.presentation.components.Footer
import com.crossplatform.sdk.presentation.components.PixComponent
import com.crossplatform.sdk.presentation.components.ShowLoadingComponent
import com.crossplatform.sdk.presentation.theme.LocalSDKColors
import com.crossplatform.sdk.presentation.viewmodel.PixScreenViewModel
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun PixScreen(
    instrumentType: String,
    onBackPress: () -> Unit
) {
    val viewModel: PixScreenViewModel = koinViewModel()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val showWebView by viewModel.showWebview.collectAsStateWithLifecycle()
    val qrState by viewModel.qrState.collectAsStateWithLifecycle()
    val ready = qrState as? PayNowUiState.Ready
    val amount by CheckoutDetailsHandler.amountFlow.collectAsStateWithLifecycle()
    val currency by CheckoutDetailsHandler.currencyFlow.collectAsStateWithLifecycle()
    val buttonColor by CheckoutDetailsHandler.buttonColorFlow.collectAsStateWithLifecycle()
    val buttonTextColor by CheckoutDetailsHandler.buttonTextColorFlow.collectAsStateWithLifecycle()
    val ctaBorderRadius by CheckoutDetailsHandler.ctaBorderRadiusFlow.collectAsStateWithLifecycle()
    val focusedBorderColor by CheckoutDetailsHandler.focusedBorderColorFlow.collectAsStateWithLifecycle()
    val unfocusedBorderColor by CheckoutDetailsHandler.unfocusedBorderColorFlow.collectAsStateWithLifecycle()
    var showCancelModal by remember { mutableStateOf(false) }

    // Leaving drops a QR that may be about to be paid, so ask first
    fun onBack() {
        if (viewModel.qrState.value is PayNowUiState.Ready) showCancelModal = true else onBackPress()
    }

    DisposableEffect(Unit) {
        viewModel.lifecycleObserver.start()
        ScreenBackInterceptor.onBack = {
            onBack()
            true
        }
        onDispose {
            viewModel.lifecycleObserver.stop()
            ScreenBackInterceptor.onBack = null
        }
    }

    BackHandler(onBack = { onBack() })

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(LocalSDKColors.current.surface)
                .verticalScroll(rememberScrollState())
        ) {
            PixComponent(
                cpf = viewModel.cpf.value,
                onCpfChange = { viewModel.cpf.value = it },
                qrImage = ready?.qrImage ?: "",
                expirySec = ready?.totalSeconds?.toLong() ?: 0L,
                copyCode = viewModel.copyCode.value,
                isExpired = qrState == PayNowUiState.Expired,
                onPay = { viewModel.pay(instrumentType) },
                onChangeCpf = { viewModel.removeQr() },
                onExpired = { viewModel.markExpired() },
                amount = amount,
                currencySymbol = currency.second,
                buttonColor = buttonColor,
                buttonTextColor = buttonTextColor,
                ctaBorderRadius = ctaBorderRadius,
                focusedBorderColor = focusedBorderColor,
                unfocusedBorderColor = unfocusedBorderColor,
                modifier = Modifier
                    .padding(16.dp)
                    .background(LocalSDKColors.current.background, RoundedCornerShape(12.dp))
                    .padding(16.dp)
            )
            Spacer(modifier = Modifier.weight(1f))
            Footer()
        }

        if (isLoading) {
            ShowLoadingComponent(Modifier.fillMaxSize())
        }

        if (showWebView) {
            WebViewScreen(
                url = viewModel.url.value,
                html = viewModel.htmlString.value,
                onBackPress = { result -> viewModel.onWebViewClosed(result) }
            )
        }
    }

    if (showCancelModal) {
        CancelPaymentModal(
            onNoClick = { showCancelModal = false },
            onYesClick = {
                showCancelModal = false
                viewModel.removeQr()
                onBackPress()
            }
        )
    }
}
