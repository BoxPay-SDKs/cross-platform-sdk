package com.crossplatform.sdk.presentation.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crossplatform.sdk.domain.model.MainScreenModel
import com.crossplatform.sdk.domain.model.SelectedPaymentMethod
import com.crossplatform.sdk.presentation.base64ToImageBitmap
import com.crossplatform.sdk.presentation.getDeviceDetails
import com.crossplatform.sdk.presentation.getInstalledUpiApps
import com.crossplatform.sdk.presentation.getPlatformContext
import com.crossplatform.sdk.presentation.isTabletDevice
import com.crossplatform.sdk.presentation.screens.CheckboxItem
import com.crossplatform.sdk.presentation.theme.LocalSDKColors
import com.crossplatform.sdk.presentation.theme.LocalSDKFonts
import com.crossplatform.sdk.presentation.toComposeColor
import crossplatformsdk.cross_platform_sdk.generated.resources.Res
import crossplatformsdk.cross_platform_sdk.generated.resources.add_icon
import crossplatformsdk.cross_platform_sdk.generated.resources.bharatpe_info
import crossplatformsdk.cross_platform_sdk.generated.resources.bhim_info
import crossplatformsdk.cross_platform_sdk.generated.resources.chervon_down
import crossplatformsdk.cross_platform_sdk.generated.resources.gpay_icon
import crossplatformsdk.cross_platform_sdk.generated.resources.gpay_info
import crossplatformsdk.cross_platform_sdk.generated.resources.ic_bharat_pe
import crossplatformsdk.cross_platform_sdk.generated.resources.ic_bhim_upi
import crossplatformsdk.cross_platform_sdk.generated.resources.ic_jupiter_pay
import crossplatformsdk.cross_platform_sdk.generated.resources.ic_mobikwik_pay
import crossplatformsdk.cross_platform_sdk.generated.resources.ic_qr
import crossplatformsdk.cross_platform_sdk.generated.resources.ic_upi
import crossplatformsdk.cross_platform_sdk.generated.resources.ic_upi_error
import crossplatformsdk.cross_platform_sdk.generated.resources.jupiter_info
import crossplatformsdk.cross_platform_sdk.generated.resources.mobikwik_info
import crossplatformsdk.cross_platform_sdk.generated.resources.other_intent_icon
import crossplatformsdk.cross_platform_sdk.generated.resources.pay_via_upi_apps_title
import crossplatformsdk.cross_platform_sdk.generated.resources.paytm_icon
import crossplatformsdk.cross_platform_sdk.generated.resources.paytm_info
import crossplatformsdk.cross_platform_sdk.generated.resources.phonepe_icon
import crossplatformsdk.cross_platform_sdk.generated.resources.phonepe_info
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import kotlin.io.encoding.ExperimentalEncodingApi

internal val upiRegex = Regex("^[a-zA-Z0-9.\\-_]{2,256}@[a-zA-Z]{3,64}$")

internal enum class UpiSection {
    NONE, INTENT, COLLECT, QR
}

/**
 * The inner UPI section after the whole UPI section is opened or closed, or the installed apps
 * arrive. Closing resets it; opening shows the apps row unless a saved UPI is already selected.
 */
internal fun upiSectionFor(
    current: UpiSection,
    isExpanded: Boolean,
    selectedId: String,
    isIntentEnabled: Boolean,
    canShowApps: Boolean
): UpiSection = when {
    !isExpanded -> UpiSection.NONE
    current == UpiSection.NONE && selectedId.isBlank() && isIntentEnabled && canShowApps -> UpiSection.INTENT
    else -> current
}

@OptIn(ExperimentalEncodingApi::class)
@Composable
internal fun UPIComponent(
    methodFlags: MainScreenModel.MethodFlags,
    savedUpiList : List<SelectedPaymentMethod>,
    onClickUpiCollectPayButton : (String, Boolean) -> Unit,
    onClickUpiIntentPayButton : (String) -> Unit,
    onClickUpiQRPayButton : () -> Unit,
    onClickSavedUpiPayButton : (String, String) -> Unit,
    onClickRadio : (String) -> Unit,
    onErrorLoadingIntent : (String) -> Unit,
    buttonColor : String,
    buttonTextColor : String,
    currencySymbol : String,
    amount : Double,
    ctaBorderRadius : Int,
    focusedTextInputBorderColor : String,
    unfocusedTextInputBorderColor : String,
    shopperToken : String?,
    selectedId : String,
    qrImage : String,
    qrTimer : Int,
    stopFunctionCall : () -> Unit,
    onQrExpired : () -> Unit = {},
    showQROnLoad : Boolean,
    isQRLoaded : Boolean,
    isBoxPayPayButtonVisible : Boolean = true,
    onVpaChanged : (String) -> Unit,
    onClickIntent : (String) -> Unit,
    isExpanded : Boolean,
    setIsExpanded : () -> Unit,
    collapsedLabel : String,
    onExpandSectionChanged : (String) -> Unit,
    isCollapsible : Boolean = true
) {
    val isSaveInstrumentCheckBoxClicked = remember {
        mutableStateOf(false)
    }

    val context = getPlatformContext()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val isTablet = isTabletDevice()
    val isIosDevice = getDeviceDetails().browser.equals("ios", true)
    var upiCollectTextInput  by remember { mutableStateOf("") }
    var upiCollectError      by remember { mutableStateOf(false) }
    var upiCollectValid      by remember { mutableStateOf(false) }
    var selectedIntent       by remember { mutableStateOf("") }
    var isGpayInstalled      by remember { mutableStateOf(false) }
    var isPhonePeInstalled   by remember { mutableStateOf(false) }
    var isPaytmInstalled     by remember { mutableStateOf(false) }
    var isBhimUpiInstalled   by remember { mutableStateOf(false) }
    var isAmazonInstalled    by remember { mutableStateOf(false) }
    var isMobikwikInstalled  by remember { mutableStateOf(false) }
    var isJupiterInstalled   by remember { mutableStateOf(false) }
    var isPopUpiInstalled    by remember { mutableStateOf(false) }
    var isBharatPeInstalled  by remember { mutableStateOf(false) }
    val installed = remember {
        mutableStateOf<List<Pair<String, String>>>(emptyList())
    }

    val rotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        label       = "chevron"
    )

    var expandedUpiSection by remember { mutableStateOf(UpiSection.NONE) }

    LaunchedEffect(Unit) {
        installed.value    = getInstalledUpiApps(context)
        onErrorLoadingIntent(installed.value.toString())
        isGpayInstalled      = installed.value.any { it.first == "gpay" }
        isPhonePeInstalled   = installed.value.any { it.first == "phonepe" }
        isPaytmInstalled     = installed.value.any { it.first == "paytm" }
        isBhimUpiInstalled   = installed.value.any { it.first == "bhim" }
        isAmazonInstalled    = installed.value.any { it.first == "amazon_pay" }
        isMobikwikInstalled  = installed.value.any { it.first == "mobikwik" }
        isJupiterInstalled   = installed.value.any { it.first == "jupiter" }
        isPopUpiInstalled    = installed.value.any { it.first == "pop" }
        isBharatPeInstalled  = installed.value.any { it.first == "bharatpe" }
    }

    var remainingTime by remember(qrTimer) {
        mutableIntStateOf(qrTimer)
    }

    LaunchedEffect(Unit) {
        if (showQROnLoad && !isQRLoaded && isTablet) {
            expandedUpiSection = UpiSection.QR
            onClickUpiQRPayButton()
        }
    }

    // Opening the section also opens the UPI apps row, so it never looks closed while
    // its surcharge is applied. Closing it resets the inner choice (and stops QR polling).
    LaunchedEffect(isExpanded, installed.value) {
        if (!isExpanded) {
            selectedIntent     = ""
            upiCollectError    = false
        }
        expandedUpiSection = upiSectionFor(
            current         = expandedUpiSection,
            isExpanded      = isExpanded,
            selectedId      = selectedId,
            isIntentEnabled = methodFlags.isUPIIntentVisible || methodFlags.isUPIOtmIntentVisible,
            canShowApps     = installed.value.isNotEmpty() || !isIosDevice
        )
    }

    LaunchedEffect(isExpanded, expandedUpiSection) {
        // Only the open component reports, so UPI and UPI mandate don't overwrite each other
        if (isExpanded) onExpandSectionChanged(expandedUpiSection.name) // "NONE" / "INTENT" / "COLLECT" / "QR"
    }

    LaunchedEffect(expandedUpiSection) {
        if (expandedUpiSection != UpiSection.QR) {
            stopFunctionCall()
            remainingTime = 0
        }
    }

    val qrIsExpired = remember {
        mutableStateOf(false)
    }

    LaunchedEffect(qrTimer) {
        qrIsExpired.value = false

        while (remainingTime > 0) {
            delay(1000)
            remainingTime--
        }

        qrIsExpired.value = true
        if(qrIsExpired.value) stopFunctionCall()
        // Real expiry only (not when the QR section was collapsed or the QR was removed)
        if (qrTimer > 0 && expandedUpiSection == UpiSection.QR) onQrExpired()
    }

    fun handleTextChange(text: String) {
        onVpaChanged(text)
        upiCollectTextInput = text
        upiCollectError     = false
        if (text.trim().isNotEmpty() && upiRegex.matches(text)) {
            upiCollectValid = true
            upiCollectError = false
        } else {
            if (text.contains("@") && (text.split("@").getOrNull(1)?.length ?: 0) >= 2) {
                upiCollectError = true
                upiCollectValid = false
            }
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, LocalSDKColors.current.divider, RoundedCornerShape(12.dp))
            .background(LocalSDKColors.current.background)
            // A collapsed card is only its header, which brings its own bottom padding
            .padding(bottom = if (isExpanded) 12.dp else 0.dp)
    ) {

        if (isCollapsible) {
            Row(
                modifier = Modifier.clickable{setIsExpanded()}.fillMaxWidth()
                    .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = if (isExpanded) 0.dp else 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter            = painterResource(Res.drawable.ic_upi),
                    contentDescription = collapsedLabel,
                    modifier           = Modifier.size(32.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = collapsedLabel,
                    fontSize = 14.sp,
                    color = LocalSDKColors.current.textPrimary,
                    fontFamily = LocalSDKFonts.current.primary,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(Modifier.weight(1f))
                Image(
                    painter            = painterResource(Res.drawable.chervon_down),
                    contentDescription = null,
                    colorFilter        = ColorFilter.tint(LocalSDKColors.current.textSecondary),
                    modifier           = Modifier
                        .size(width = 20.dp, height = 30.dp)
                        .rotate(rotation)
                )
            }
            if (isExpanded) {
                HorizontalDivider(
                    color    = LocalSDKColors.current.divider,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
        }

        if(isExpanded) {
            // --- Saved UPI Array ---
            if (savedUpiList.isNotEmpty()) {
                savedUpiList.forEachIndexed { _, provider ->
                    PaymentSelector(
                        id                  = provider.id,
                        title               = provider.displayName,
                        imageUrl            = provider.imageUrl,
                        isSelected          = provider.id == selectedId,
                        instrumentTypeValue = provider.instrumentType,
                        isLastUsed          = false,
                        onPress             = {
                            expandedUpiSection = UpiSection.NONE
                            onClickRadio(it)
                            selectedIntent = ""
                            upiCollectError   = false
                        },
                        onProceedForward    = { displayValue, instrumentValue ->
                            onClickSavedUpiPayButton(instrumentValue, displayValue )
                        },
                        brandColor          = buttonColor,
                        buttonTextColor     = buttonTextColor,
                        currencySymbol      = currencySymbol,
                        amount              = amount,
                        ctaBorderRadius     = ctaBorderRadius,
                        drawableResource    = Res.drawable.ic_upi_error,
                        isBoxPayPayButtonVisible = isBoxPayPayButtonVisible
                    )
                    HorizontalDivider(
                        color     = LocalSDKColors.current.divider,
                        thickness = 1.dp,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }

            Spacer(Modifier.padding(vertical = 6.dp))
            // --- UPI Intent ---
            if (methodFlags.isUPIIntentVisible || methodFlags.isUPIOtmIntentVisible) {
                if(installed.value.isNotEmpty() || !isIosDevice) {
                    UpiExpandableHeader(
                        icon        = Res.drawable.other_intent_icon, // swap for whatever icon you want here
                        label       = stringResource(Res.string.pay_via_upi_apps_title),
                        isExpanded  = expandedUpiSection == UpiSection.INTENT,
                        buttonColor = buttonColor,
                        onClick     = {
                            expandedUpiSection = if (expandedUpiSection == UpiSection.INTENT) UpiSection.NONE else UpiSection.INTENT
                            upiCollectError   = false
                            selectedIntent    = ""
                            onClickRadio("")
                        }
                    )
                }

                if (expandedUpiSection == UpiSection.INTENT) {
                    Row(
                        modifier              = Modifier.fillMaxWidth().padding(start = 16.dp,end = 16.dp, top = 8.dp).horizontalScroll(
                            rememberScrollState()
                        ),
                        horizontalArrangement = Arrangement.spacedBy(32.dp)
                    ) {
                        if (isGpayInstalled) {
                            UpiIntentItem(
                                label       = stringResource(Res.string.gpay_info),
                                icon        = Res.drawable.gpay_icon,
                                isSelected  = selectedIntent == "GPay",
                                buttonColor = buttonColor,
                                onClick     = {
                                    upiCollectError   = false
                                    selectedIntent    = "GPay"
                                    onClickRadio("")
                                    onClickIntent(selectedIntent)
                                }
                            )
                        }
                        if (isPhonePeInstalled) {
                            UpiIntentItem(
                                label       = stringResource(Res.string.phonepe_info),
                                icon        = Res.drawable.phonepe_icon,
                                isSelected  = selectedIntent == "PhonePe",
                                buttonColor = buttonColor,
                                onClick     = {
                                    upiCollectError   = false
                                    selectedIntent    = "PhonePe"
                                    onClickRadio("")
                                    onClickIntent(selectedIntent)
                                }
                            )
                        }
                        if (isPaytmInstalled) {
                            UpiIntentItem(
                                label       = stringResource(Res.string.paytm_info),
                                icon        = Res.drawable.paytm_icon,
                                isSelected  = selectedIntent == "PayTm",
                                buttonColor = buttonColor,
                                onClick     = {
                                    upiCollectError   = false
                                    selectedIntent    = "PayTm"
                                    onClickRadio("")
                                    onClickIntent(selectedIntent)
                                }
                            )
                        }
                        if(isBhimUpiInstalled) {
                            UpiIntentItem(
                                label       = stringResource(Res.string.bhim_info),
                                icon        = Res.drawable.ic_bhim_upi,
                                isSelected  = selectedIntent == "BHIM",
                                buttonColor = buttonColor,
                                onClick     = {
                                    upiCollectError   = false
                                    selectedIntent    = "BHIM"
                                    onClickRadio("")
                                    onClickIntent(selectedIntent)
                                }
                            )
                        }
//                if (isAmazonInstalled) {
//                    UpiIntentItem(
//                        label       = "AmazonPay",
//                        icon        = Res.drawable.ic_amazon_pay,
//                        isSelected  = selectedIntent == "AmazonPay",
//                        buttonColor = buttonColor,
//                        onClick     = {
//                            upiCollectVisible = false
//                            upiCollectError   = false
//                            selectedIntent    = "AmazonPay"
//                            onClickRadio("")
//                            upiQRVisible = false
//                            onClickIntent(selectedIntent)
//                        }
//                    )
//                }
                        if (isMobikwikInstalled) {
                            UpiIntentItem(
                                label       = stringResource(Res.string.mobikwik_info),
                                icon        = Res.drawable.ic_mobikwik_pay,
                                isSelected  = selectedIntent == "Mobikwik",
                                buttonColor = buttonColor,
                                onClick     = {
                                    upiCollectError   = false
                                    selectedIntent    = "Mobikwik"
                                    onClickRadio("")
                                    onClickIntent(selectedIntent)
                                }
                            )
                        }
                        if (isBharatPeInstalled) {
                            UpiIntentItem(
                                label       = stringResource(Res.string.bharatpe_info),
                                icon        = Res.drawable.ic_bharat_pe,
                                isSelected  = selectedIntent == "BharatPe",
                                buttonColor = buttonColor,
                                onClick     = {
                                    upiCollectError   = false
                                    selectedIntent    = "BharatPe"
                                    onClickRadio("")
                                    onClickIntent(selectedIntent)
                                }
                            )
                        }
                        if (isJupiterInstalled) {
                            UpiIntentItem(
                                label       = stringResource(Res.string.jupiter_info),
                                icon        = Res.drawable.ic_jupiter_pay,
                                isSelected  = selectedIntent == "Jupiter",
                                buttonColor = buttonColor,
                                onClick     = {
                                    upiCollectError   = false
                                    selectedIntent    = "Jupiter"
                                    onClickRadio("")
                                    onClickIntent(selectedIntent)
                                }
                            )
                        }
//                if (isPopUpiInstalled) {
//                    UpiIntentItem(
//                        label       = "Pop UPI",
//                        icon        = Res.drawable.ic_amazon_pay,
//                        isSelected  = selectedIntent == "pop",
//                        buttonColor = buttonColor,
//                        onClick     = {
//                            upiCollectVisible = false
//                            upiCollectError   = false
//                            selectedIntent    = "Pop"
//                            onClickRadio("")
//                            upiQRVisible = false
//                            onClickIntent(selectedIntent)
//                        }
//                    )
//                }
                        if(!isIosDevice) {
                            UpiIntentItem(
                                label       = "Others",
                                icon        = Res.drawable.other_intent_icon,
                                isSelected  = false,
                                buttonColor = buttonColor,
                                onClick     = {
                                    upiCollectError   = false
                                    selectedIntent    = ""
                                    onClickUpiIntentPayButton(selectedIntent)
                                    onClickRadio("")
                                }
                            )
                        }
                    }

                    // --- Pay via Intent Button ---
                    if (selectedIntent.isNotEmpty() && isBoxPayPayButtonVisible) {
                        Spacer(modifier = Modifier.height(12.dp))
                        PayButton(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .clip(RoundedCornerShape(ctaBorderRadius.dp))
                                .background(buttonColor.toComposeColor())
                                .clickable {
                                    onClickUpiIntentPayButton(selectedIntent)
                                },
                            text   = "Pay",
                            amount = amount,
                            currencySymbol = currencySymbol,
                            buttonTextColor = buttonTextColor,
                            isValid = true
                        )
                    }
                }
            }

            // --- UPI Collect ---
            if (methodFlags.isUPICollectVisible || methodFlags.isUPIOtmCollectVisible) {
                val showDivider = (methodFlags.isUPIIntentVisible || methodFlags.isUPIOtmIntentVisible) && (installed.value.isNotEmpty() || !isIosDevice)
                if (showDivider) {
                    HorizontalDivider(
                        color    = LocalSDKColors.current.divider,
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 16.dp)
                    )
                }

                UpiExpandableHeader(
                    icon        = Res.drawable.add_icon,
                    label       = "Add new UPI Id",
                    isExpanded  = expandedUpiSection == UpiSection.COLLECT,
                    buttonColor = buttonColor,
                    onClick     = {
                        expandedUpiSection  = if (expandedUpiSection == UpiSection.COLLECT) UpiSection.NONE else UpiSection.COLLECT
                        selectedIntent    = ""
                        onClickRadio("")
                        onClickIntent(selectedIntent)
                    }
                )

                // --- Collect Input ---
                if (expandedUpiSection == UpiSection.COLLECT) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value         = upiCollectTextInput,
                        onValueChange = { handleTextChange(it) },
                        label         = {
                            Text(
                                text       = "Enter UPI Id",
                                fontFamily = LocalSDKFonts.current.primary,
                                fontWeight = FontWeight.Normal,
                                color      = LocalSDKColors.current.textPrimary,
                            )
                        },
                        isError      = upiCollectError,
                        trailingIcon = {
                            if (upiCollectError) {
                                Image(
                                    painter            = painterResource(Res.drawable.ic_upi_error),
                                    contentDescription = null,
                                    modifier           = Modifier.size(20.dp)
                                )
                            }
                        },
                        shape    = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                        textStyle = TextStyle(
                            fontFamily = LocalSDKFonts.current.primary,
                            fontWeight = FontWeight.Normal,
                            fontSize = 14.sp
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            // Border
                            focusedBorderColor   = focusedTextInputBorderColor.toComposeColor(),
                            unfocusedBorderColor = unfocusedTextInputBorderColor.toComposeColor(),
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions( onDone = {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                        }),
                    )

                    if (upiCollectError) {
                        Text(
                            text       = "Please enter a valid UPI Id",
                            color      = Color.Red,
                            fontSize   = 12.sp,
                            fontFamily = LocalSDKFonts.current.primary,
                            modifier   = Modifier.padding(top = 4.dp, start = 12.dp, end = 12.dp)
                        )
                    }
                    if(!shopperToken.isNullOrBlank()) {
                        Row(
                            modifier          = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp, start = 12.dp, end = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CheckboxItem(
                                isChecked   = isSaveInstrumentCheckBoxClicked.value,
                                buttonColor = buttonColor,
                                onClick     = { isSaveInstrumentCheckBoxClicked.value = !isSaveInstrumentCheckBoxClicked.value }
                            )
                            Text(
                                text       = "Save UPI ID for future usage",
                                fontFamily = LocalSDKFonts.current.primary,
                                fontWeight = FontWeight.Normal,
                                fontSize   = 14.sp,
                                color      = LocalSDKColors.current.textPrimary,
                                modifier   = Modifier.padding(start = 6.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if(isBoxPayPayButtonVisible) {
                        PayButton(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                                .clip(RoundedCornerShape(ctaBorderRadius.dp))
                                .background(if (upiCollectValid) buttonColor.toComposeColor()
                                else LocalSDKColors.current.divider)
                                .clickable(enabled = upiCollectValid) {
                                    onClickUpiCollectPayButton(upiCollectTextInput, isSaveInstrumentCheckBoxClicked.value)
                                },
                            text   = "Verify & Pay",
                            amount = amount,
                            currencySymbol = currencySymbol,
                            buttonTextColor = buttonTextColor,
                            isValid = upiCollectValid
                        )
                    }
                }
            }

            // --- UPI QR (Tablet only) ---
            if ((methodFlags.isUPIQRVisible || methodFlags.isUPIOtmQRVisible) && isTablet) {
                if (((methodFlags.isUPIIntentVisible || methodFlags.isUPIOtmIntentVisible) && installed.value.isNotEmpty()) ||
                    (methodFlags.isUPICollectVisible || methodFlags.isUPIOtmCollectVisible)
                ) {
                    HorizontalDivider(
                        color    = LocalSDKColors.current.divider,
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 16.dp)
                    )
                }

                UpiExpandableHeader(
                    icon        = Res.drawable.ic_qr,
                    label       = "Pay Using QR",
                    isExpanded  = expandedUpiSection == UpiSection.QR,
                    buttonColor = buttonColor,
                    onClick     = {
                        expandedUpiSection = if (expandedUpiSection == UpiSection.QR) UpiSection.NONE else UpiSection.QR
                        onClickUpiQRPayButton()
                    }
                )
            }

            // --- QR Image ---
            if (expandedUpiSection == UpiSection.QR && qrImage.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier          = Modifier.fillMaxWidth().padding(start = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(contentAlignment = Alignment.Center) {

                        Image(
                            bitmap = base64ToImageBitmap(qrImage),
                            contentDescription = "Payment QR",
                            modifier = Modifier
                                .size(250.dp)
                                .blur(if (qrIsExpired.value) 12.dp else 0.dp)
                        )
                        if (qrIsExpired.value) {
                            Text(
                                text     = "↻ Retry",
                                color    = buttonColor.toComposeColor(),
                                fontFamily = LocalSDKFonts.current.primary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clickable { onClickUpiQRPayButton() }.background(LocalSDKColors.current.background, RoundedCornerShape(12.dp)).padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Column {
                        Text(
                            text       = "Scan & Pay with UPI Application",
                            fontFamily = LocalSDKFonts.current.primary,
                            fontWeight = FontWeight.Normal,
                            fontSize   = 14.sp,
                            color      = LocalSDKColors.current.textPrimary,
                        )
                        Text(
                            text       = "QR code will expire in",
                            fontFamily = LocalSDKFonts.current.primary,
                            fontWeight = FontWeight.Normal,
                            fontSize   = 14.sp,
                            color      = LocalSDKColors.current.textPrimary,
                        )
                        Text(
                            text       = formatTime(remainingTime),
                            color      = buttonColor.toComposeColor(),
                            fontFamily = LocalSDKFonts.current.primary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize   = 18.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UpiIntentItem(
    label      : String,
    icon       : DrawableResource,
    isSelected : Boolean,
    buttonColor: String,
    onClick    : () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(12.dp))
                .border(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = if (isSelected) buttonColor.toComposeColor() else LocalSDKColors.current.background,
                    shape = RoundedCornerShape(12.dp)
                )
                .clickable { onClick() },
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter            = painterResource(icon),
                contentDescription = label,
                modifier           = Modifier.size(32.dp)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text       = label,
            fontSize   = 12.sp,
            fontFamily = LocalSDKFonts.current.primary,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
            color      = if (isSelected) buttonColor.toComposeColor() else LocalSDKColors.current.textPrimary
        )
    }
}

// --- Reusable: Expandable Header ---
@Composable
internal fun UpiExpandableHeader(
    icon       : DrawableResource,
    label      : String,
    isExpanded : Boolean,
    buttonColor: String,
    onClick    : () -> Unit
) {
    val rotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        label       = "chevron"
    )

    Row(
        modifier          = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter            = painterResource(icon),
            contentDescription = null,
            colorFilter = ColorFilter.tint(buttonColor.toComposeColor()),
            modifier           = Modifier
                .size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text       = label,
            color      = buttonColor.toComposeColor(),
            fontFamily = LocalSDKFonts.current.primary,
            fontWeight = FontWeight.SemiBold,
            fontSize   = 14.sp,
            modifier   = Modifier.weight(1f)
        )
        Image(
            painter            = painterResource(Res.drawable.chervon_down),
            contentDescription = null,
                    colorFilter        = ColorFilter.tint(LocalSDKColors.current.textSecondary),
            modifier           = Modifier
                .size(width = 20.dp, height = 30.dp)
                .rotate(rotation)
        )
    }
}

internal fun formatTime(totalSeconds: Int): String {
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60

    return minutes.toString().padStart(2, '0') +
            ":" +
            seconds.toString().padStart(2, '0')
}