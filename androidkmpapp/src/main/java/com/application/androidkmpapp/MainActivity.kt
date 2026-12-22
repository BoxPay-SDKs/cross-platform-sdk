package com.application.androidkmpapp

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.application.androidkmpapp.ui.theme.CrossplatformsdkTheme
import com.crossplatform.BoxPayActivity
import com.crossplatform.BoxPayElementsView
import com.crossplatform.sdk.data.handler.BoxPayElementsHandler
import com.crossplatform.sdk.data.handler.SDKPaymentResponseHandler
import com.crossplatform.sdk.data.model.SDKPaymentResponse

class MainActivity : ComponentActivity() {
    private val paymentResult = mutableStateOf<SDKPaymentResponse?>(null)

    // null = show TokenScreen; non-null = show inline Elements with our own button
    private val elementsConfig = mutableStateOf<BoxPayConfig?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        BoxPayElementsView.register(this)
        enableEdgeToEdge()
        setContent {
            CrossplatformsdkTheme {
                Column(modifier = Modifier.statusBarsPadding()) {
                    val config = elementsConfig.value
                    if (config == null) {
                        TokenScreen(
                            onProceed = { cfg ->
                                if (cfg.paymentMethodList.isEmpty()) {
                                    openBoxPayCheckout(cfg)
                                } else {
                                    // Elements + merchant button → render inline
                                    SDKPaymentResponseHandler.set(::onPaymentResult)
                                    elementsConfig.value = cfg
                                }
                            }
                        )
                    } else {
                        val handler = remember { BoxPayElementsHandler() }
                        val isPayable by handler.isPayable.collectAsStateWithLifecycle()

                        Box(modifier = Modifier.fillMaxSize()) {
                            AndroidView(
                                modifier = Modifier.fillMaxWidth(),
                                factory = { context ->
                                    BoxPayElementsView.create(
                                        context = context,
                                        handler = handler,
                                        token = config.token,
                                        isTestEnv = config.isTestEnv,
                                        shopperToken = config.shopperToken,
                                        showQROnLoad = config.showQROnLoad,
                                        isSICheckBoxChecked = config.isSICheckBoxChecked,
                                        isSICheckBoxEnabled = config.isSICheckBoxEnabled,
                                        ctaBorderRadius = config.ctaBorderRadius,
                                        focusedTextInputBorderColor = config.focusedTextInputBorderColor,
                                        unfocusedTextInputBorderColor = config.unfocusedTextInputBorderColor,
                                        paymentMethodList = config.paymentMethodList,
                                        fontFamily = config.fontFamily,
                                        isBoxPayProceedButtonVisible = config.isBoxPayPayButtonVisible
                                    )
                                }
                            )

                            if (!config.isBoxPayPayButtonVisible) {
                                Button(
                                    onClick = { handler.pay() },
                                    enabled = isPayable,
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 32.dp).align(Alignment.BottomCenter)
                                ) {
                                    Text(
                                        text = if (isPayable) "Pay Now" else "Select a payment method",
                                        fontWeight = FontWeight.SemiBold,
                                        color = if(isPayable) Color(0xFF1ca672) else Color(0xFF4F4D55),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            paymentResult.value?.let { result ->
                AlertDialog(
                    onDismissRequest = { paymentResult.value = null },
                    title = {
                        Text(
                            text = "Payment Result",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 18.sp
                        )
                    },
                    text = {
                        Text(
                            text = result.toString(),
                            fontSize = 14.sp
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            paymentResult.value = null
                            elementsConfig.value = null
                        }) {
                            Text("OK")
                        }
                    }
                )
            }
        }
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (BoxPayElementsView.handleActivityResult(this, requestCode, resultCode, data)) return
        super.onActivityResult(requestCode, resultCode, data)
    }

    fun openBoxPayCheckout(config: BoxPayConfig) {
        SDKPaymentResponseHandler.set(::onPaymentResult)
        val intent = BoxPayActivity.createIntent(
            context = this,
            token = config.token,
            isTestEnv = config.isTestEnv,
            shopperToken = config.shopperToken,
            showQROnLoad = config.showQROnLoad,
            isSICheckBoxChecked = config.isSICheckBoxChecked,
            isSICheckBoxEnabled = config.isSICheckBoxEnabled,
            isFailedScreenVisible = config.isFailedScreenVisible,
            isSuccessScreenVisible = config.isSuccessScreenVisible,
            ctaBorderRadius = config.ctaBorderRadius,
            focusedTextInputBorderColor = config.focusedTextInputBorderColor,
            unfocusedTextInputBorderColor = config.unfocusedTextInputBorderColor,
            fontFamily = config.fontFamily,
            themeMode = config.themeMode,
        )
        startActivity(intent)
    }

    fun onPaymentResult(result: SDKPaymentResponse) {
        paymentResult.value = result
    }
}
