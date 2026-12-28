package com.crossplatform

import android.content.Context
import android.content.Intent
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import com.crossplatform.sdk.BoxPayCommonElements
import com.crossplatform.sdk.data.handler.BoxPayElementsHandler
import com.crossplatform.sdk.data.handler.CommonSDKDismissHandler
import com.crossplatform.sdk.domain.model.PaymentMethodTab
import com.crossplatform.sdk.payments.AffirmSDK
import com.crossplatform.sdk.payments.AffirmSupport
import com.crossplatform.sdk.payments.RevolutPaySDK
import com.crossplatform.sdk.payments.RevolutPaySupport

object BoxPayElementsView {

    /**
     * Needed for Revolut Pay and Affirm express checkout: call from the host activity's onCreate(),
     * before setContent(). Without it those two buttons stay hidden. Google Pay does not need it.
     * Affirm also needs com.affirm:affirm-android-sdk in the host app; without it Affirm is skipped.
     */
    @JvmStatic
    fun register(activity: ComponentActivity) {
        if (RevolutPaySupport.isAvailable()) {
            RevolutPaySDK.register(activity)
        }
        if (AffirmSupport.isAvailable()) {
            AffirmSDK.register(activity)
        }
    }

    /**
     * Affirm returns its result here: forward the host activity's onActivityResult().
     * Returns true when the result belonged to Affirm.
     */
    @JvmStatic
    fun handleActivityResult(
        activity: ComponentActivity,
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ): Boolean = AffirmSupport.isAvailable() &&
            AffirmSDK.handleActivityResult(activity, requestCode, resultCode, data)

    @JvmStatic
    @JvmOverloads
    fun create(
        context: Context,
        handler: BoxPayElementsHandler,
        token: String,
        isTestEnv: Boolean,
        shopperToken: String? = null,
        showQROnLoad: Boolean = false,
        isSICheckBoxChecked: Boolean = false,
        isSICheckBoxEnabled: Boolean = false,
        ctaBorderRadius: Int = 12,
        focusedTextInputBorderColor: String = "#2D2B32",
        unfocusedTextInputBorderColor: String = "#ADACB0",
        paymentMethodList: List<String> = emptyList(),
        fontFamily: String? = null,
        isBoxPayProceedButtonVisible : Boolean
    ): View {
        val paymentMethodTabs = paymentMethodList.mapNotNull { method ->
            runCatching { PaymentMethodTab.valueOf(method.uppercase()) }.getOrNull()
        }

        return ComposeView(context).apply {
            // merchant controls their own screen; if they need a close hook, expose it.
            setContent {
                DisposableEffect(Unit) { onDispose { CommonSDKDismissHandler.releaseSession() } }
                Box(modifier = Modifier.fillMaxWidth().wrapContentHeight()) {
                    BoxPayCommonElements(
                        paymentMethodList = paymentMethodTabs,
                        token = token,
                        isTestEnv = isTestEnv,
                        // merchant owns the button → hide the SDK's internal one
                        isBoxPayProceedButtonVisible = isBoxPayProceedButtonVisible,
                        shopperToken = shopperToken,
                        showQROnLoad = showQROnLoad,
                        ctaBorderRadius = ctaBorderRadius,
                        isSICheckBoxChecked = isSICheckBoxChecked,
                        isSICheckBoxEnabled = isSICheckBoxEnabled,
                        focusedTextInputBorderColor = focusedTextInputBorderColor,
                        unfocusedTextInputBorderColor = unfocusedTextInputBorderColor,
                        fontFamily = fontFamily,
                        handler = handler,        // SDK publishes validity + submit
                    )
                }
            }
        }
    }
}