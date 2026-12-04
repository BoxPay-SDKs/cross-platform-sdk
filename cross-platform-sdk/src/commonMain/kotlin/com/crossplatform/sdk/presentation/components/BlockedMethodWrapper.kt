package com.crossplatform.sdk.presentation.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.crossplatform.sdk.presentation.theme.LocalSDKFonts
import crossplatformsdk.cross_platform_sdk.generated.resources.Res
import crossplatformsdk.cross_platform_sdk.generated.resources.method_limit_reached_label
import org.jetbrains.compose.resources.stringResource

/**
 * Greys out [content] and swallows every tap on it when the payment method has no attempts left.
 * The "Limit reached" label is drawn next to the title by the method's own header. When [isBlocked] is false, [content] is shown untouched.
 */
@Composable
internal fun BlockedMethodWrapper(
    isBlocked: Boolean,
    content: @Composable () -> Unit
) {
    if (!isBlocked) {
        content()
        return
    }
    Box(modifier = Modifier.fillMaxWidth()) {
        Box(modifier = Modifier.alpha(0.5f)) { content() }
        // Transparent overlay: consumes taps so the greyed-out method cannot be used.
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        )
    }
}

/** "Limit reached" tag, shown on the right of a payment method's title. */
@Composable
internal fun LimitReachedLabel(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(Res.string.method_limit_reached_label),
        fontSize = 12.sp,
        fontFamily = LocalSDKFonts.current.primary,
        fontWeight = FontWeight.Medium,
        color = Color(0xFFD32F2F),
        modifier = modifier
    )
}
