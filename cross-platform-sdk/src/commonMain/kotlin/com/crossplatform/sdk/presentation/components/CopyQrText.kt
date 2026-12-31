package com.crossplatform.sdk.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crossplatform.sdk.presentation.theme.LocalSDKColors
import com.crossplatform.sdk.presentation.toComposeColor
import crossplatformsdk.cross_platform_sdk.generated.resources.Res
import crossplatformsdk.cross_platform_sdk.generated.resources.code_copied
import crossplatformsdk.cross_platform_sdk.generated.resources.copy_code_cta
import org.jetbrains.compose.resources.stringResource

/**
 * The text behind a payment QR (e.g. the PIX copy-and-paste code) with a button to copy it.
 * Long codes are shortened on screen; the whole code is always copied.
 */
@Composable
internal fun CopyQrText(
    qrText: String,
    buttonColor: String,
    borderRadius: Int
) {
    val clipboard = LocalClipboardManager.current
    var isCopied by remember(qrText) { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = qrText,
            fontSize = 13.sp,
            color = LocalSDKColors.current.textSecondary,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedButton(
            onClick = {
                clipboard.setText(AnnotatedString(qrText))
                isCopied = true
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(borderRadius.dp),
            border = BorderStroke(1.dp, buttonColor.toComposeColor())
        ) {
            Text(
                text = stringResource(if (isCopied) Res.string.code_copied else Res.string.copy_code_cta),
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = buttonColor.toComposeColor()
            )
        }
    }
}
