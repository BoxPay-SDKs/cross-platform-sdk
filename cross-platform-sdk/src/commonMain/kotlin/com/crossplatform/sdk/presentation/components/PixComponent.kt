package com.crossplatform.sdk.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crossplatform.sdk.domain.model.CPF_LENGTH
import com.crossplatform.sdk.domain.model.formatCpf
import com.crossplatform.sdk.presentation.base64ToImageBitmap
import com.crossplatform.sdk.presentation.currentTimeMillis
import com.crossplatform.sdk.presentation.formatTimer
import com.crossplatform.sdk.presentation.theme.LocalSDKColors
import com.crossplatform.sdk.presentation.theme.LocalSDKFonts
import com.crossplatform.sdk.presentation.toComposeColor
import crossplatformsdk.cross_platform_sdk.generated.resources.Res
import crossplatformsdk.cross_platform_sdk.generated.resources.pay_cta
import crossplatformsdk.cross_platform_sdk.generated.resources.pix_change_cpf_cta
import crossplatformsdk.cross_platform_sdk.generated.resources.pix_code_copied_info
import crossplatformsdk.cross_platform_sdk.generated.resources.pix_copy_code_cta
import crossplatformsdk.cross_platform_sdk.generated.resources.pix_copy_paste_info
import crossplatformsdk.cross_platform_sdk.generated.resources.pix_copy_paste_title
import crossplatformsdk.cross_platform_sdk.generated.resources.pix_cpf_label
import crossplatformsdk.cross_platform_sdk.generated.resources.pix_scan_info
import crossplatformsdk.cross_platform_sdk.generated.resources.qr_expired_desc_info
import crossplatformsdk.cross_platform_sdk.generated.resources.qr_valid_info
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

private val ErrorRed = Color(0xFFD32F2F)

/**
 * CPF form, QR and "copia e cola" code in one place, for the full checkout and Elements.
 * While [qrImage] shows, the CPF and pay button are read-only. [isPayButtonVisible] is false
 * when the merchant draws their own pay button.
 */
@Composable
internal fun PixComponent(
    cpf: String,
    onCpfChange: (String) -> Unit,
    qrImage: String,
    expirySec: Long,
    copyCode: String?,
    isExpired: Boolean,
    onPay: () -> Unit,
    onChangeCpf: () -> Unit,
    onExpired: () -> Unit,
    amount: Double,
    currencySymbol: String,
    buttonColor: String,
    buttonTextColor: String,
    ctaBorderRadius: Int,
    focusedBorderColor: String,
    unfocusedBorderColor: String,
    modifier: Modifier = Modifier,
    isPayButtonVisible: Boolean = true
) {
    val isLocked = qrImage.isNotEmpty()
    val canPay = !isLocked && cpf.length == CPF_LENGTH

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CpfField(
            cpf = cpf,
            isEditable = !isLocked,
            onCpfChange = { input -> onCpfChange(input.filter { it in '0'..'9' }.take(CPF_LENGTH)) },
            focusedBorderColor = focusedBorderColor,
            unfocusedBorderColor = unfocusedBorderColor
        )

        if (isLocked) {
            TextButton(
                onClick = onChangeCpf,
                modifier = Modifier.align(Alignment.End)
            ) {
                Text(
                    text = stringResource(Res.string.pix_change_cpf_cta),
                    fontFamily = LocalSDKFonts.current.primary,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp,
                    color = LocalSDKColors.current.textPrimary,
                    textDecoration = TextDecoration.Underline
                )
            }
        }

        if (isExpired) {
            Text(
                text = stringResource(Res.string.qr_expired_desc_info),
                fontFamily = LocalSDKFonts.current.primary,
                fontSize = 14.sp,
                color = ErrorRed,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            )
        }

        if (isPayButtonVisible) {
            PayButton(
                text = stringResource(Res.string.pay_cta),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = if (isLocked) 4.dp else 16.dp)
                    .clip(RoundedCornerShape(ctaBorderRadius.dp))
                    .background(
                        if (canPay) buttonColor.toComposeColor()
                        else LocalSDKColors.current.divider
                    )
                    .clickable(enabled = canPay) { onPay() },
                amount = amount,
                currencySymbol = currencySymbol,
                isValid = canPay,
                buttonTextColor = buttonTextColor
            )
        }

        if (isLocked) {
            PixQrSection(qrImage, expirySec, copyCode, onExpired, buttonColor, ctaBorderRadius)
        }
    }
}

@Composable
private fun CpfField(
    cpf: String,
    isEditable: Boolean,
    onCpfChange: (String) -> Unit,
    focusedBorderColor: String,
    unfocusedBorderColor: String
) {
    val focusManager = LocalFocusManager.current
    val colors = LocalSDKColors.current

    OutlinedTextField(
        value = cpf,
        onValueChange = { input ->
            onCpfChange(input)
            // The iOS number pad has no "done" key
            if (input.count { it.isDigit() } >= CPF_LENGTH) focusManager.clearFocus()
        },
        enabled = isEditable,
        label = {
            Text(
                text = stringResource(Res.string.pix_cpf_label),
                fontFamily = LocalSDKFonts.current.primary,
                fontSize = 14.sp,
                color = colors.textPrimary
            )
        },
        placeholder = {
            Text(
                text = "000.000.000-00",
                fontFamily = LocalSDKFonts.current.primary,
                fontSize = 16.sp,
                color = colors.textSecondary.copy(alpha = 0.6f)
            )
        },
        singleLine = true,
        visualTransformation = CpfVisualTransformation,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        shape = RoundedCornerShape(8.dp),
        textStyle = TextStyle(
            fontFamily = LocalSDKFonts.current.primary,
            fontWeight = FontWeight.Normal,
            fontSize = 16.sp,
            color = if (isEditable) colors.textPrimary else colors.textSecondary
        ),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = focusedBorderColor.toComposeColor(),
            unfocusedBorderColor = unfocusedBorderColor.toComposeColor(),
            disabledBorderColor = colors.divider,
            disabledTextColor = colors.textSecondary,
            disabledContainerColor = colors.surfaceVariant
        ),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun PixQrSection(
    qrImage: String,
    expirySec: Long,
    copyCode: String?,
    onExpired: () -> Unit,
    buttonColor: String,
    ctaBorderRadius: Int
) {
    // An image that cannot be drawn must not take the screen down; the code below still works
    val qrBitmap = remember(qrImage) { runCatching { base64ToImageBitmap(qrImage) }.getOrNull() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 20.dp)
            .border(1.dp, LocalSDKColors.current.divider, RoundedCornerShape(12.dp))
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (qrBitmap != null) {
            Image(
                bitmap = qrBitmap,
                contentDescription = stringResource(Res.string.pix_scan_info),
                modifier = Modifier.size(220.dp)
            )
            Text(
                text = stringResource(Res.string.pix_scan_info),
                fontFamily = LocalSDKFonts.current.primary,
                fontSize = 14.sp,
                color = LocalSDKColors.current.textPrimary,
                textAlign = TextAlign.Center
            )
        }
        val expiresAtMillis = remember(qrImage) { currentTimeMillis() + expirySec * 1000 }
        PixQrTimer(expiresAtMillis = expiresAtMillis, onExpired = onExpired)
        copyCode?.let {
            PixCopyPasteCode(code = it, buttonColor = buttonColor, ctaBorderRadius = ctaBorderRadius)
        }
    }
}

@Composable
private fun PixQrTimer(expiresAtMillis: Long, onExpired: () -> Unit) {
    // Counts from the clock, so it is still right after time spent in the bank app
    fun secondsLeft() = ((expiresAtMillis - currentTimeMillis()) / 1000).coerceAtLeast(0)
    var remainingSeconds by remember(expiresAtMillis) { mutableStateOf(secondsLeft()) }

    LaunchedEffect(expiresAtMillis) {
        while (remainingSeconds > 0) {
            delay(1000)
            remainingSeconds = secondsLeft()
        }
        onExpired()
    }

    Text(
        text = "${stringResource(Res.string.qr_valid_info)} ${formatTimer(remainingSeconds)}",
        fontFamily = LocalSDKFonts.current.primary,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        color = ErrorRed
    )
}

@Suppress("DEPRECATION") // LocalClipboard has no common way to build a text entry
@Composable
private fun PixCopyPasteCode(code: String, buttonColor: String, ctaBorderRadius: Int) {
    val clipboard = LocalClipboardManager.current
    var isCopied by remember(code) { mutableStateOf(false) }

    LaunchedEffect(isCopied) {
        if (isCopied) {
            delay(2000)
            isCopied = false
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(Res.string.pix_copy_paste_title),
            fontFamily = LocalSDKFonts.current.primary,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            color = LocalSDKColors.current.textPrimary
        )
        Text(
            text = stringResource(Res.string.pix_copy_paste_info),
            fontFamily = LocalSDKFonts.current.primary,
            fontSize = 13.sp,
            color = LocalSDKColors.current.textSecondary
        )
        Text(
            text = code,
            fontFamily = LocalSDKFonts.current.primary,
            fontSize = 13.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            color = LocalSDKColors.current.textPrimary,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(LocalSDKColors.current.surfaceVariant)
                .padding(12.dp)
        )
        OutlinedButton(
            onClick = {
                clipboard.setText(AnnotatedString(code))
                isCopied = true
            },
            shape = RoundedCornerShape(ctaBorderRadius.dp),
            border = BorderStroke(1.dp, buttonColor.toComposeColor()),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = stringResource(
                    if (isCopied) Res.string.pix_code_copied_info else Res.string.pix_copy_code_cta
                ),
                fontFamily = LocalSDKFonts.current.primary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                color = buttonColor.toComposeColor()
            )
        }
    }
}

/** Shows the stored digits as 000.000.000-00. */
internal object CpfVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val formatted = formatCpf(text.text)
        return TransformedText(AnnotatedString(formatted), object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int =
                offset + listOf(3, 6, 9).count { offset > it }

            override fun transformedToOriginal(offset: Int): Int =
                formatted.take(offset).count { it.isDigit() }
        })
    }
}
