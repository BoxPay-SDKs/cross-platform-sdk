package com.crossplatform.sdk.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import org.jetbrains.compose.resources.DrawableResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.crossplatform.sdk.data.handler.CheckoutDetailsHandler
import com.crossplatform.sdk.presentation.formatAmount
import com.crossplatform.sdk.presentation.getDeviceDetails
import com.crossplatform.sdk.presentation.rememberOtpAutoReader
import com.crossplatform.sdk.presentation.theme.LocalSDKFonts
import com.crossplatform.sdk.presentation.toComposeColor
import crossplatformsdk.cross_platform_sdk.generated.resources.Res
import crossplatformsdk.cross_platform_sdk.generated.resources.cancel_cta
import crossplatformsdk.cross_platform_sdk.generated.resources.card_ending_in
import crossplatformsdk.cross_platform_sdk.generated.resources.continue_on_bank_page_cta
import crossplatformsdk.cross_platform_sdk.generated.resources.enter_otp_desc
import crossplatformsdk.cross_platform_sdk.generated.resources.enter_otp_error_message
import crossplatformsdk.cross_platform_sdk.generated.resources.enter_otp_info
import crossplatformsdk.cross_platform_sdk.generated.resources.enter_otp_title
import crossplatformsdk.cross_platform_sdk.generated.resources.ic_amex_safekey
import crossplatformsdk.cross_platform_sdk.generated.resources.ic_card
import crossplatformsdk.cross_platform_sdk.generated.resources.ic_diners
import crossplatformsdk.cross_platform_sdk.generated.resources.ic_maestro
import crossplatformsdk.cross_platform_sdk.generated.resources.ic_mastercard_securecode
import crossplatformsdk.cross_platform_sdk.generated.resources.ic_rupay
import crossplatformsdk.cross_platform_sdk.generated.resources.ic_verified_by_visa
import crossplatformsdk.cross_platform_sdk.generated.resources.native_otp_page_timer
import crossplatformsdk.cross_platform_sdk.generated.resources.pay_cta
import crossplatformsdk.cross_platform_sdk.generated.resources.resend_otp_cta
import crossplatformsdk.cross_platform_sdk.generated.resources.resend_otp_info
import crossplatformsdk.cross_platform_sdk.generated.resources.resend_otp_timer
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import com.crossplatform.sdk.presentation.theme.LocalSDKColors
import kotlinx.coroutines.flow.first

// Reserves room at the bottom of the scrollable content so the resend row
// isn't hidden underneath the pinned footer overlay.
private val FOOTER_RESERVED_HEIGHT = 40.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NativeOTPBottomSheet(
    sheetState: SheetState,
    onClickProceed : (otp : String) -> Unit,
    onClickUrl : () -> Unit,
    onClickCancel : () -> Unit,
    onClickResend : () -> Unit,
    minOtpField: Int,
    maxOtpField: Int,
    cardBrand: String,
    isOtpInvalid: Boolean,
    isLoading : Boolean,
    onPageTimerExpired : () -> Unit,
    issuerBankName : String,
    cardLast4 : String
) {
    val buttonTextColor = CheckoutDetailsHandler.buttonTextColorFlow.collectAsStateWithLifecycle()
    val buttonColor = CheckoutDetailsHandler.buttonColorFlow.collectAsStateWithLifecycle()
    val ctaBorderRadius = CheckoutDetailsHandler.ctaBorderRadiusFlow.collectAsStateWithLifecycle()
    val currencyFlow = CheckoutDetailsHandler.currencyFlow.collectAsStateWithLifecycle()
    val (_, currencyCode) = currencyFlow.value
    val amount = CheckoutDetailsHandler.amountFlow.collectAsStateWithLifecycle()

    val accentColor = buttonColor.value.toComposeColor()
    var contentHeightPx by remember { mutableStateOf(0) }
    val density = LocalDensity.current
    val resendCount = remember { mutableStateOf(0) }
    val cooldownSecondsLeft = remember { mutableStateOf(0) }
    val resendExhausted = resendCount.value >= MAX_RESEND_ATTEMPTS
    val resendEnabled = !resendExhausted && cooldownSecondsLeft.value <= 0
    val latestIsLoading by rememberUpdatedState(isLoading)
    val latestOnPageTimerExpired by rememberUpdatedState(onPageTimerExpired)

    var secondsLeft by remember { mutableStateOf(PAGE_TIMEOUT_SECONDS) }

    LaunchedEffect(Unit) {
        while (isActive && secondsLeft > 0) {
            delay(1_000)
            secondsLeft -= 1
        }
        if (secondsLeft <= 0) {
            snapshotFlow { latestIsLoading }.first { !it }
            latestOnPageTimerExpired()
        }
    }

    val cardSelectedIcon = when(cardBrand.lowercase()) {
        "visa" -> Res.drawable.ic_verified_by_visa
        "mastercard" -> Res.drawable.ic_mastercard_securecode
        "americanexpress" -> Res.drawable.ic_amex_safekey
        "maestro" -> Res.drawable.ic_maestro
        "rupay" -> Res.drawable.ic_rupay
        "diners" -> Res.drawable.ic_diners
        else -> Res.drawable.ic_card
    }

    // Held above the sheet content: the content is swapped for the loader while the
    // OTP is checked, and anything remembered inside it would be lost.
    val otpDigits = remember { mutableStateListOf(*Array(maxOtpField) { "" }) }
    val focusRequesters = remember { List(maxOtpField) { FocusRequester() } }

    var showOtpError by remember { mutableStateOf(false) }

    LaunchedEffect(isOtpInvalid) {
        if (isOtpInvalid) showOtpError = true
    }

    // expectedLength = maxOtpField: gates auto-read so a partial,
    // still-in-progress autofill (e.g. 4 of 6 digits typed in so far
    // by iOS) never gets accepted as the complete code. See
    // OtpAutoReader.kt (iOS) for why that specifically matters there.
    val otpAutoReader = rememberOtpAutoReader(expectedLength = maxOtpField, minLength = minOtpField) { code ->
        code.take(maxOtpField).forEachIndexed { i, char ->
            otpDigits[i] = char.toString()
        }
        showOtpError = false
        // Not while a request is in flight, so the OTP is never submitted twice.
        if (code.length >= minOtpField && !latestIsLoading) {
            onClickProceed(code)
        }
    }

    DisposableEffect(Unit) {
        otpAutoReader.start()
        onDispose { otpAutoReader.stop() }
    }

    val scope = rememberCoroutineScope()

    ModalBottomSheet(
        onDismissRequest = {
            // Only the back button gets here (swipe and scrim are vetoed by the sheet
            // state). Back has already hidden the sheet, so bring it back, otherwise
            // its invisible window blocks the whole screen.
            scope.launch { sheetState.show() }
            if (!latestIsLoading) onClickCancel()
        },
        sheetState = sheetState
    ) {
        if (isLoading) {
            ShowLoadingComponent(Modifier.fillMaxWidth()
                .then(
                    if (contentHeightPx > 0)
                        Modifier.height(with(density) { contentHeightPx.toDp() })
                    else
                        Modifier.wrapContentSize() // fallback for the very first load, before we've measured anything
                ))
        } else {
            val keyboardController = LocalSoftwareKeyboardController.current
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 10.dp)
                    .imePadding()
                    .onGloballyPositioned { coordinates ->
                        contentHeightPx = coordinates.size.height
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {

                // ---- Header bar: expiry chip ----
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Start,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TimerChip(
                        text = stringResource(Res.string.native_otp_page_timer, formatTime(secondsLeft)),
                        accentColor = accentColor
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // ---- Card summary: brand icon | "<bank> ending in <last4>" | amount ----
                CardSummaryRow(
                    iconRes = cardSelectedIcon,
                    bankText = stringResource(Res.string.card_ending_in, issuerBankName, cardLast4),
                    amountText = "$currencyCode ${formatAmount(amount.value)}"
                )

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = stringResource(Res.string.enter_otp_title),
                    fontFamily = LocalSDKFonts.current.primary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 18.sp,
                    color = LocalSDKColors.current.textPrimary
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = stringResource(Res.string.enter_otp_desc),
                    textAlign = TextAlign.Center,
                    color = Color(0xFF6B6D76),
                    fontFamily = LocalSDKFonts.current.primary,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )

                Spacer(modifier = Modifier.height(24.dp))

                // ---- OTP boxes ----
                OtpBoxRow(
                    digits = otpDigits,
                    focusRequesters = focusRequesters,
                    boxCount = maxOtpField,
                    accentColor = accentColor,
                    isError = showOtpError,
                    onDigitEdited = { showOtpError = false },
                    onDone = { keyboardController?.hide() }
                )

                if (showOtpError) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(Res.string.enter_otp_error_message),
                        fontFamily = LocalSDKFonts.current.primary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFFD92D20)
                    )
                }

                Spacer(modifier = Modifier.height(28.dp))

                val enteredOtp = otpDigits.joinToString("")

                val isProceedEnabled = enteredOtp.length >= minOtpField &&
                        otpDigits.take(enteredOtp.length).none { it.isEmpty() }

                PayButton(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 16.dp)
                        .shadow(
                            elevation = if (isProceedEnabled) 6.dp else 0.dp,
                            shape = RoundedCornerShape(ctaBorderRadius.value.dp),
                            clip = false
                        )
                        .clip(RoundedCornerShape(ctaBorderRadius.value.dp))
                        .background(
                            if (isProceedEnabled) accentColor
                            else LocalSDKColors.current.divider
                        )
                        .clickable(enabled = isProceedEnabled) {
                            onClickProceed(enteredOtp)
                        },
                    amount = amount.value,
                    currencySymbol = currencyCode,
                    isValid = isProceedEnabled,
                    buttonTextColor = buttonTextColor.value,
                    text = stringResource(Res.string.pay_cta)
                )

                Spacer(modifier = Modifier.height(20.dp))

                LaunchedEffect(cooldownSecondsLeft.value > 0, resendCount) {
                    while (isActive && cooldownSecondsLeft.value > 0) {
                        delay(1_000)
                        cooldownSecondsLeft.value -= 1
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = stringResource(Res.string.enter_otp_info),
                        fontFamily = LocalSDKFonts.current.primary,
                        fontSize = 14.sp,
                        color = Color(0xFF6B6D76)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    TextButton(
                        onClick = {
                            resendCount.value += 1
                            cooldownSecondsLeft.value = RESEND_COOLDOWN_SECONDS
                            if (resendEnabled) {
                                otpAutoReader.start() // re-arm SMS listener for the new OTP
                                otpDigits.indices.forEach { otpDigits[it] = "" }
                                showOtpError = false
                                onClickResend()
                            }
                        },
                        enabled = resendEnabled
                    ) {
                        Text(
                            text = when {
                                resendExhausted -> stringResource(Res.string.resend_otp_info)
                                cooldownSecondsLeft.value > 0 -> stringResource(Res.string.resend_otp_timer, formatTime(cooldownSecondsLeft.value))
                                else -> stringResource(Res.string.resend_otp_cta)
                            },
                            fontFamily = LocalSDKFonts.current.primary,
                            fontSize = 14.sp,
                            fontWeight = if (resendEnabled) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (resendEnabled) accentColor else Color(0xFF9A9CA5)
                        )
                    }
                }

                // Reserves space so the resend row above never sits behind the
                // pinned footer (Cancel / Continue on Bank page) overlay below.
                Spacer(modifier = Modifier.height(FOOTER_RESERVED_HEIGHT))

                Row(
                    modifier = Modifier
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(onClick = onClickCancel) {
                        Text(
                            text = stringResource(Res.string.cancel_cta),
                            fontFamily = LocalSDKFonts.current.primary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF6B6D76)
                        )
                    }
                    TextButton(onClick = onClickUrl) {
                        Text(
                            text = stringResource(Res.string.continue_on_bank_page_cta),
                            fontFamily = LocalSDKFonts.current.primary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            textDecoration = TextDecoration.Underline,
                            color = accentColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun KeyboardDoneBar(
    accentColor: Color,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val imeVisible = getDeviceDetails().browser.equals("ios", true) && WindowInsets.ime.getBottom(LocalDensity.current) > 0

    AnimatedVisibility(
        visible = imeVisible,
        modifier = modifier,
        enter = fadeIn() + slideInVertically(initialOffsetY = { it }),
        exit = fadeOut() + slideOutVertically(targetOffsetY = { it })
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(LocalSDKColors.current.surface)
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(onClick = onDone) {
                Text(
                    text = "Done",
                    fontFamily = LocalSDKFonts.current.primary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = accentColor
                )
            }
        }
    }
}

@Composable
private fun CardSummaryRow(
    iconRes: DrawableResource,
    bankText: String,
    amountText: String
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color(0xFFF9F9F8))
            .border(1.dp, Color(0xFFE1E1E6), shape)
            .padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        Image(
            painter = painterResource(iconRes),
            contentDescription = null,
            modifier = Modifier.size(44.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = bankText,
            modifier = Modifier.weight(1f),
            fontFamily = LocalSDKFonts.current.primary,
            fontSize = 13.sp,
            color = Color(0xFF6B6D76),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = amountText,
            fontFamily = LocalSDKFonts.current.primary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = LocalSDKColors.current.textPrimary
        )
    }
}

@Composable
private fun TimerChip(text: String, accentColor: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(accentColor.copy(alpha = 0.1f))
            .padding(horizontal = 14.dp, vertical = 6.dp)
    ) {
        Text(
            text = text,
            fontFamily = LocalSDKFonts.current.primary,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            color = accentColor
        )
    }
}

@Composable
private fun OtpBoxRow(
    digits: androidx.compose.runtime.snapshots.SnapshotStateList<String>,
    focusRequesters: List<FocusRequester>,
    boxCount: Int,
    accentColor: Color,
    isError: Boolean,
    onDigitEdited: () -> Unit,
    onDone: () -> Unit
) {
    val errorColor = Color(0xFFD92D20)

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        for (index in 0 until boxCount) {
            val hasDigit = digits[index].isNotEmpty()
            val isLastBox = index == boxCount - 1

            OutlinedTextField(
                value = digits[index],
                onValueChange = { newValue ->
                    val digit = newValue.takeLast(1).filter { it.isDigit() }
                    digits[index] = digit
                    onDigitEdited()
                    when {
                        digit.isNotEmpty() && index < boxCount - 1 ->
                            focusRequesters[index + 1].requestFocus()
                        digit.isEmpty() && index > 0 && newValue.isEmpty() ->
                            focusRequesters[index - 1].requestFocus()
                    }
                },
                // weight(1f) instead of a fixed size: divides available row width
                // evenly across however many boxes there are, so it stays correct
                // on narrow phones and for any maxOtpField count. Height stays
                // fixed since that doesn't need to flex with screen width.
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .focusRequester(focusRequesters[index]),
                singleLine = true,
                isError = isError,
                shape = RoundedCornerShape(12.dp),
                textStyle = LocalTextStyle.current.copy(
                    textAlign = TextAlign.Center,
                    fontFamily = LocalSDKFonts.current.primary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 20.sp,
                    color = LocalSDKColors.current.textPrimary
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = if (isError) errorColor else accentColor,
                    unfocusedBorderColor = when {
                        isError -> errorColor
                        hasDigit -> accentColor.copy(alpha = 0.5f)
                        else -> Color(0xFFE1E1E6)
                    },
                    errorBorderColor = errorColor,
                    focusedContainerColor = if (isError) errorColor.copy(alpha = 0.06f) else accentColor.copy(alpha = 0.06f),
                    unfocusedContainerColor = when {
                        isError -> errorColor.copy(alpha = 0.06f)
                        hasDigit -> accentColor.copy(alpha = 0.06f)
                        else -> LocalSDKColors.current.surface
                    },
                    errorContainerColor = errorColor.copy(alpha = 0.06f),
                    cursorColor = if (isError) errorColor else accentColor
                ),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.NumberPassword,
                    imeAction = if (isLastBox) ImeAction.Done else ImeAction.Next
                ),
                keyboardActions = KeyboardActions(
                    onNext = { focusRequesters.getOrNull(index + 1)?.requestFocus() },
                    onDone = { onDone() }
                )
            )
        }
    }
}

private const val PAGE_TIMEOUT_SECONDS = 3 * 60
private const val RESEND_COOLDOWN_SECONDS = 60
private const val MAX_RESEND_ATTEMPTS = 3