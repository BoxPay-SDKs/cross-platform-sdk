package com.crossplatform

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.ComposeUIViewController
import com.crossplatform.sdk.BoxPayCommonCheckout
import com.crossplatform.sdk.data.handler.CommonSDKDismissHandler
import com.crossplatform.sdk.presentation.components.LocaleManager
import com.crossplatform.sdk.presentation.theme.BoxPayThemeMode

/**
 * KMP entry point consumed from Swift / Objective-C.
 *
 * @param themeMode Controls the colour scheme the SDK uses.
 *   Pass [BoxPayThemeMode.DEFAULT], [BoxPayThemeMode.DARK], or
 *   [BoxPayThemeMode.SYSTEM] (default – follows the device dark-mode setting).
 *   Use [BoxPayThemeMode.DEFAULT] or [BoxPayThemeMode.DARK] when your app manages
 *   its own theme and does not rely on the system setting.
 */
fun BoxPayViewController(
    token : String,
    isTestEnv: Boolean,
    shopperToken: String?,
    isSuccessScreenVisible: Boolean,
    isFailedScreenVisible: Boolean,
    showQROnLoad: Boolean,
    ctaBorderRadius: Int,
    isSICheckBoxChecked: Boolean,
    isSICheckBoxEnabled: Boolean,
    focusedTextInputBorderColor: String,
    unfocusedTextInputBorderColor: String,
    onDismiss: () -> Unit,
    fontFamily : String?,
    themeMode: BoxPayThemeMode = BoxPayThemeMode.SYSTEM,
) = ComposeUIViewController(
    // Don't crash host apps whose Info.plist lacks CADisableMinimumFrameDurationOnPhone.
    configure = {
        enforceStrictPlistSanityCheck = false
        warnIfHighRefreshRateKeyMissing()
    }
) {
    CommonSDKDismissHandler.setCloseSDK { onDismiss() }
    DisposableEffect(Unit) { onDispose { CommonSDKDismissHandler.releaseSession() } }
    val localeManager = LocaleManager()
    // Keep the header below the status bar, as BoxPayActivity does on Android.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.systemBars)
    ) {
        BoxPayCommonCheckout(
            token = token,
            isTestEnv = isTestEnv,
            shopperToken = shopperToken,
            isSuccessScreenVisible = isSuccessScreenVisible,
            isFailedScreenVisible = isFailedScreenVisible,
            showQROnLoad = showQROnLoad,
            ctaBorderRadius = ctaBorderRadius,
            isSICheckBoxChecked = isSICheckBoxChecked,
            isSICheckBoxEnabled = isSICheckBoxEnabled,
            focusedTextInputBorderColor = focusedTextInputBorderColor,
            unfocusedTextInputBorderColor = unfocusedTextInputBorderColor,
            fontFamily = fontFamily,
            localeManager = localeManager,
            themeMode = themeMode,
        )
    }
}
