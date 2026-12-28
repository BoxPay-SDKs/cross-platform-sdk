package com.crossplatform

import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.window.ComposeUIViewController
import com.crossplatform.sdk.BoxPayCommonElements
import com.crossplatform.sdk.data.handler.BoxPayElementsHandler
import com.crossplatform.sdk.data.handler.CommonSDKDismissHandler
import com.crossplatform.sdk.domain.model.PaymentMethodTab

/**
 * Embeddable payment methods for Swift / Objective-C.
 *
 * @param paymentMethodList tabs to show, in this order (case is ignored): UPI, CARDS, WALLET,
 *   NETBANKING, BUYNOWPAYLATER, EMI, and the express checkout ones GOOGLEPAY, APPLEPAY,
 *   REVOLUTPAY, AFFIRM. A single method that cannot be used shows why; among several,
 *   unusable ones are hidden.
 *
 * Express checkout on iOS:
 * - Apple Pay needs a merchant identifier, see ApplePayConfiguration.
 * - Revolut Pay needs RevolutPayBridgeRegistry.executor set by the host app.
 * - Affirm is optional: it needs AffirmBridgeRegistry.executor set by the host app, or it is not
 *   offered. See affirm/README.md.
 * - Google Pay is not available.
 */
fun BoxPayElementsViewController(
    token : String,
    isTestEnv: Boolean,
    shopperToken: String? = null,
    showQROnLoad: Boolean = false,
    ctaBorderRadius: Int = 12,
    isSICheckBoxChecked: Boolean = false,
    isSICheckBoxEnabled: Boolean = false,
    focusedTextInputBorderColor: String = "#2D2B32",
    unfocusedTextInputBorderColor: String = "#ADACB0",
    paymentMethodList: List<String> = emptyList(),
    isBoxPayProceedButtonVisible: Boolean,
    fontFamily: String? = null,
    handler: BoxPayElementsHandler?,
    onDismiss: () -> Unit
) = ComposeUIViewController(
    // Don't crash host apps whose Info.plist lacks CADisableMinimumFrameDurationOnPhone.
    configure = {
        enforceStrictPlistSanityCheck = false
        warnIfHighRefreshRateKeyMissing()
    }
) {
    val paymentMethodTabs = paymentMethodList.mapNotNull { method ->
        runCatching { PaymentMethodTab.valueOf(method.uppercase()) }.getOrNull()
    }

    CommonSDKDismissHandler.setCloseSDK { onDismiss() }
    DisposableEffect(Unit) { onDispose { CommonSDKDismissHandler.releaseSession() } }
    BoxPayCommonElements(
        paymentMethodList = paymentMethodTabs,
        token = token,
        isTestEnv = isTestEnv,
        shopperToken = shopperToken,
        showQROnLoad = showQROnLoad,
        ctaBorderRadius = ctaBorderRadius,
        isSICheckBoxChecked = isSICheckBoxChecked,
        isSICheckBoxEnabled = isSICheckBoxEnabled,
        focusedTextInputBorderColor = focusedTextInputBorderColor,
        unfocusedTextInputBorderColor = unfocusedTextInputBorderColor,
        isBoxPayProceedButtonVisible = isBoxPayProceedButtonVisible,
        fontFamily = fontFamily,
        handler = handler
    )
}