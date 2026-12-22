package com.crossplatform.sdk.presentation.screens

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.crossplatform.sdk.data.handler.CheckoutDetailsHandler
import com.crossplatform.sdk.domain.handler.AffirmCheckoutItem
import com.crossplatform.sdk.domain.handler.AffirmExpressCheckoutConfig
import com.crossplatform.sdk.domain.handler.ApplePayExpressCheckoutConfig
import com.crossplatform.sdk.domain.handler.ExpressCheckoutLineItem
import com.crossplatform.sdk.domain.handler.ExpressCheckoutPaymentRequest
import com.crossplatform.sdk.domain.handler.ExpressCheckoutPaymentResult
import com.crossplatform.sdk.domain.handler.GooglePayExpressCheckoutConfig
import com.crossplatform.sdk.domain.handler.RevolutPayExpressCheckoutConfig
import com.crossplatform.sdk.domain.handler.handleApplePayResult
import com.crossplatform.sdk.domain.model.MainScreenModel
import com.crossplatform.sdk.domain.model.PaymentMethodTab
import com.crossplatform.sdk.domain.model.TransactionStatusEnum
import com.crossplatform.sdk.presentation.buildGooglePayLineItems
import com.crossplatform.sdk.presentation.components.ExpressCheckout
import com.crossplatform.sdk.presentation.components.ShowUpdateAmountBottomSheet
import com.crossplatform.sdk.presentation.getAffirmAddress
import com.crossplatform.sdk.presentation.isPresentInSurchargeModel
import com.crossplatform.sdk.presentation.isTabletDevice
import com.crossplatform.sdk.presentation.payableAmount
import com.crossplatform.sdk.presentation.rememberExpressCheckoutPaymentHandler
import com.crossplatform.sdk.presentation.theme.LocalSDKFonts
import com.crossplatform.sdk.presentation.viewmodel.BoxPayElementsViewModel
import crossplatformsdk.cross_platform_sdk.generated.resources.Res
import crossplatformsdk.cross_platform_sdk.generated.resources.apple_pay_unavailable_desc
import crossplatformsdk.cross_platform_sdk.generated.resources.apple_pay_unavailable_header
import crossplatformsdk.cross_platform_sdk.generated.resources.cancel_cta
import crossplatformsdk.cross_platform_sdk.generated.resources.method_not_available_on_device
import crossplatformsdk.cross_platform_sdk.generated.resources.sub_total_info
import org.jetbrains.compose.resources.stringResource

/**
 * The express checkout tabs: Google Pay, Apple Pay, Revolut Pay and Affirm. Draws the button for
 * the [selected] tab, with the same surcharge confirmation and requests as the full checkout.
 * The result reaches the merchant through SDKPaymentResponseHandler.
 *
 * Keep this composed while a payment is loading and hide only the button with [showButtons],
 * otherwise the pending Google Pay and Revolut Pay results are lost.
 */
@Composable
internal fun ElementsExpressCheckout(
    viewModel   : BoxPayElementsViewModel,
    response    : MainScreenModel,
    buttons     : List<PaymentMethodTab>,
    selected    : PaymentMethodTab?,
    isTestEnv   : Boolean,
    showButtons : Boolean,
) {
    if (response.status == TransactionStatusEnum.EXPIRED ||
        response.status == TransactionStatusEnum.SUCCESS ||
        response.status == TransactionStatusEnum.PROCESSING ||
        response.paymentsAttemptExhausted
    ) return

    val surchargeDetails by CheckoutDetailsHandler.surchargeDetailsFlow.collectAsStateWithLifecycle()
    val amountBeforeSurcharge by CheckoutDetailsHandler.amountBeforeSurchargeFlow.collectAsStateWithLifecycle()
    val discountAmount by CheckoutDetailsHandler.discountAmountFlow.collectAsStateWithLifecycle()
    val currencyFlow by CheckoutDetailsHandler.currencyFlow.collectAsStateWithLifecycle()
    val (_, currencyCode) = currencyFlow
    val merchantName by CheckoutDetailsHandler.merchantNameFlow.collectAsStateWithLifecycle()
    val ctaBorderRadius by CheckoutDetailsHandler.ctaBorderRadiusFlow.collectAsStateWithLifecycle()
    val buttonColor by CheckoutDetailsHandler.buttonColorFlow.collectAsStateWithLifecycle()
    val buttonTextColor by CheckoutDetailsHandler.buttonTextColorFlow.collectAsStateWithLifecycle()

    val paymentHandler = rememberExpressCheckoutPaymentHandler(isTestEnv)

    // Method waiting for the shopper to accept its surcharge
    var surchargeMethod by remember { mutableStateOf("") }
    var isApplePayUnavailable by remember { mutableStateOf(false) }

    // Before any method-specific surcharge
    val baseAmount = payableAmount(
        amountBeforeSurcharge - discountAmount, surchargeDetails, "", "", isTabletDevice()
    )

    val googleConfig = GooglePayExpressCheckoutConfig(
        gateway = response.googlePayAdditionData?.gateway ?: "",
        merchantName = response.googlePayAdditionData?.merchantName ?: "",
        siteReference = response.googlePayAdditionData?.siteReference ?: "",
        merchantId = response.googlePayAdditionData?.merchantId ?: "",
        allowedPaymentMethods = response.googlePayAdditionData?.allowedPaymentMethods ?: emptyList()
    )

    val applePayConfig = ApplePayExpressCheckoutConfig(
        gateway = response.applePayAdditionData?.gateway ?: "",
        merchantName = response.applePayAdditionData?.merchantName ?: "",
        siteReference = response.applePayAdditionData?.siteReference ?: "",
        merchantCapabilities = response.applePayAdditionData?.merchantCapabilities ?: emptyList(),
        supportedNetworks = response.applePayAdditionData?.supportedNetworks ?: emptyList(),
        merchantIdentifier = response.applePayAdditionData?.merchantIdentifier,
        countryCode = response.applePayAdditionData?.countryCode
    )

    fun affirmConfig() = AffirmExpressCheckoutConfig(
        publicKey = response.affirmPublicKey ?: "",
        merchantName = merchantName,
        items = response.orderDetails?.items?.takeIf { it.isNotEmpty() }?.map { item ->
            AffirmCheckoutItem(
                name = item.imageTitle ?: "Item",
                sku = item.imageTitle ?: "",
                unitPrice = item.amount ?: 0.0,
                quantity = item.imageQty ?: 1
            )
        } ?: listOf(
            AffirmCheckoutItem(name = "Order total", sku = "order-total", unitPrice = baseAmount, quantity = 1)
        ),
        shippingAmount = response.orderDetails?.shippingAmount ?: 0.0,
        taxAmount = response.orderDetails?.taxAmount ?: 0.0,
        shippingAddress = getAffirmAddress(),
        orderId = response.orderId
    )

    fun request(amount: Double, lineItems: List<ExpressCheckoutLineItem> = emptyList()) =
        ExpressCheckoutPaymentRequest(
            amount = amount,
            currencyCode = currencyCode,
            countryCode = response.countryCode,
            lineItems = lineItems,
            totalLabel = merchantName.ifBlank { "Total" }
        )

    // The sheet was closed or the wallet failed before BoxPay was called
    fun onWalletFailed() {
        viewModel.isBoxPayAnimationLoading.value = false
        CheckoutDetailsHandler.setStatus(TransactionStatusEnum.FAILED.name)
        viewModel.deliverPaymentResult()
    }

    fun startGooglePay(amount: Double, lineItems: List<ExpressCheckoutLineItem>) {
        val surchargeList = viewModel.resolveExpressSurchargeList("googlepay")
        viewModel.isBoxPayAnimationLoading.value = true
        paymentHandler.launchGooglePay(request(amount, lineItems), googleConfig) { result ->
            when (result) {
                is ExpressCheckoutPaymentResult.Success -> viewModel.postExpressPayment(
                    "wallet/googlepay-direct", "wallet", result.googleToken ?: "", surchargeList
                )
                is ExpressCheckoutPaymentResult.Cancelled -> viewModel.isBoxPayAnimationLoading.value = false
                is ExpressCheckoutPaymentResult.Failure -> onWalletFailed()
            }
        }
    }

    fun startApplePay(amount: Double, lineItems: List<ExpressCheckoutLineItem>) {
        val surchargeList = viewModel.resolveExpressSurchargeList("applepay")
        viewModel.isBoxPayAnimationLoading.value = true
        paymentHandler.launchApplePay(request(amount, lineItems), applePayConfig) { result ->
            handleApplePayResult(
                result = result,
                amountToRestore = amountBeforeSurcharge,
                onPay = { token ->
                    viewModel.postExpressPayment("wallet/applepay-direct", "wallet", token, surchargeList)
                },
                onStopLoader = { viewModel.isBoxPayAnimationLoading.value = false },
                onUnavailable = { isApplePayUnavailable = true },
                onFailed = { onWalletFailed() }
            )
        }
    }

    fun startRevolutPay() {
        // BoxPay returns the order token first; the effect below then opens Revolut
        viewModel.postExpressPayment(
            "wallet/revolutpay",
            "wallet",
            CheckoutDetailsHandler.checkoutDetails.token,
            viewModel.resolveExpressSurchargeList("revolutpay")
        )
    }

    fun startAffirm(amount: Double) {
        val surchargeList = viewModel.resolveExpressSurchargeList("affirm")
        viewModel.isBoxPayAnimationLoading.value = true
        paymentHandler.launchAffirm(request(amount), affirmConfig(), isTestEnv) { result ->
            when (result) {
                is ExpressCheckoutPaymentResult.Success -> viewModel.postExpressPayment(
                    "bnpl/affirm", "buynowpaylater", result.checkoutToken ?: "", surchargeList
                )
                is ExpressCheckoutPaymentResult.Cancelled -> viewModel.isBoxPayAnimationLoading.value = false
                is ExpressCheckoutPaymentResult.Failure -> onWalletFailed()
            }
        }
    }

    LaunchedEffect(viewModel.revolutOrderToken.value) {
        val orderToken = viewModel.revolutOrderToken.value
        if (orderToken.isBlank()) return@LaunchedEffect
        viewModel.revolutOrderToken.value = ""
        val config = RevolutPayExpressCheckoutConfig(
            revolutReturnUrl = viewModel.revolutReturnUrl.value,
            orderToken = orderToken,
            merchantPublicKey = response.revolutPublicKey ?: ""
        )
        paymentHandler.launchRevolutPay(request(baseAmount), config, isTestEnv) { result ->
            when (result) {
                is ExpressCheckoutPaymentResult.Success -> viewModel.startFetchStatusPolling("")
                is ExpressCheckoutPaymentResult.Cancelled -> viewModel.isBoxPayAnimationLoading.value = false
                is ExpressCheckoutPaymentResult.Failure -> onWalletFailed()
            }
        }
    }

    // Null until Google Pay has answered
    val googlePayAvailability by produceState<Boolean?>(initialValue = null, key1 = googleConfig) {
        value = paymentHandler.isGooglePayAvailable(googleConfig)
    }

    val showApplePay = PaymentMethodTab.APPLEPAY in buttons && response.methodFlags.isApplePayVisible && paymentHandler.isApplePayAvailable()
    val showGooglePay = PaymentMethodTab.GOOGLEPAY in buttons && response.methodFlags.isGooglePayVisible && googlePayAvailability == true
    val showRevolutPay = PaymentMethodTab.REVOLUTPAY in buttons && response.methodFlags.isRevolutPayVisible && paymentHandler.isRevolutPayAvailable()
    val showAffirm = PaymentMethodTab.AFFIRM in buttons && response.methodFlags.isAffirmPayVisible && paymentHandler.isAffirmAvailable()

    // Google Pay is not counted out until it has answered
    val unavailable = buttons.filterNot {
        when (it) {
            PaymentMethodTab.GOOGLEPAY -> showGooglePay ||
                    (response.methodFlags.isGooglePayVisible && googlePayAvailability == null)
            PaymentMethodTab.APPLEPAY -> showApplePay
            PaymentMethodTab.REVOLUTPAY -> showRevolutPay
            PaymentMethodTab.AFFIRM -> showAffirm
            else -> true
        }
    }.toSet()
    SideEffect { viewModel.unavailableButtons.value = unavailable }

    fun onClick(method: String, start: () -> Unit) {
        viewModel.removeQRFromView()
        if (isPresentInSurchargeModel(surchargeDetails, method)) surchargeMethod = method
        else start()
    }

    if (showButtons && selected != null && selected in buttons) {
        val isApplePay = selected == PaymentMethodTab.APPLEPAY && showApplePay
        val isGooglePay = selected == PaymentMethodTab.GOOGLEPAY && showGooglePay
        val isRevolutPay = selected == PaymentMethodTab.REVOLUTPAY && showRevolutPay
        val isAffirm = selected == PaymentMethodTab.AFFIRM && showAffirm
        val isEnabled = when (selected) {
            PaymentMethodTab.GOOGLEPAY -> response.methodFlags.isGooglePayVisible
            PaymentMethodTab.APPLEPAY -> response.methodFlags.isApplePayVisible
            PaymentMethodTab.REVOLUTPAY -> response.methodFlags.isRevolutPayVisible
            else -> response.methodFlags.isAffirmPayVisible
        }

        if (isApplePay || isGooglePay || isRevolutPay || isAffirm) {
            ExpressCheckout(
                showApplePay = isApplePay,
                showGooglePay = isGooglePay,
                showRevolutPay = isRevolutPay,
                showAffirm = isAffirm,
                onClickApplePay = { onClick("applepay") { startApplePay(baseAmount, emptyList()) } },
                onClickGooglePay = { onClick("googlepay") { startGooglePay(baseAmount, emptyList()) } },
                onClickRevolut = { onClick("revolutpay") { startRevolutPay() } },
                onClickAffirm = { onClick("affirm") { startAffirm(baseAmount) } },
                config = googleConfig,
            )
        } else if (isEnabled && selected in unavailable) {
            // A token that does not enable it is reported by ElementsContent
            MethodMessage(Res.string.method_not_available_on_device, selected, Modifier.padding(horizontal = 16.dp))
        }
    }

    if (surchargeMethod.isNotEmpty()) {
        val subTotalLabel = stringResource(Res.string.sub_total_info)
        ShowUpdateAmountBottomSheet(
            selectedMethod = surchargeMethod,
            onClickProceed = { total ->
                val method = surchargeMethod
                surchargeMethod = ""
                // The sheet stores the surcharged total; the other components must keep the order amount
                CheckoutDetailsHandler.setAmount(amountBeforeSurcharge)
                fun lineItems() = buildGooglePayLineItems(surchargeDetails, total, subTotalLabel, method)
                when (method) {
                    "googlepay" -> startGooglePay(total, lineItems())
                    "applepay" -> startApplePay(total, lineItems())
                    "revolutpay" -> startRevolutPay()
                    "affirm" -> startAffirm(total)
                }
            },
            onClick = { surchargeMethod = "" },
            surchargeDetails = surchargeDetails,
            currencySymbol = currencyCode,
            amount = baseAmount,
            ctaBorderRadius = ctaBorderRadius,
            buttonColor = buttonColor,
            buttonTextColor = buttonTextColor
        )
    }

    if (isApplePayUnavailable) {
        AlertDialog(
            onDismissRequest = { isApplePayUnavailable = false },
            title = {
                Text(stringResource(Res.string.apple_pay_unavailable_header), fontFamily = LocalSDKFonts.current.primary)
            },
            text = {
                Text(stringResource(Res.string.apple_pay_unavailable_desc), fontFamily = LocalSDKFonts.current.primary)
            },
            confirmButton = {
                TextButton(onClick = { isApplePayUnavailable = false }) {
                    Text(stringResource(Res.string.cancel_cta), fontFamily = LocalSDKFonts.current.primary)
                }
            }
        )
    }
}
