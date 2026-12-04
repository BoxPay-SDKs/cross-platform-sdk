package com.crossplatform.sdk.presentation

import com.crossplatform.sdk.presentation.components.LimitReachedLabel
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crossplatform.sdk.presentation.theme.LocalSDKColors
import com.crossplatform.sdk.presentation.theme.LocalSDKFonts
import crossplatformsdk.cross_platform_sdk.generated.resources.Res
import crossplatformsdk.cross_platform_sdk.generated.resources.chervon_down
import org.jetbrains.compose.resources.painterResource

@Composable
internal fun ChevronIcon() {
    Image(
        painter = painterResource(Res.drawable.chervon_down),
        contentDescription = null,
        colorFilter = ColorFilter.tint(LocalSDKColors.current.textSecondary),
        modifier = Modifier
            .padding(bottom = 10.dp)
            .size(width = 30.dp, height = 30.dp)
            .rotate(-90f)
            .padding(end = 10.dp)
    )
}

@Composable
internal fun SectionTitle(title: String, isBlocked: Boolean = false) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier.padding(bottom = 8.dp, start = 16.dp, end = 16.dp, top = 16.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
    ) {
        Text(
            text       = title,
            fontFamily = LocalSDKFonts.current.primary,
            fontWeight = FontWeight.SemiBold,
            fontSize   = 14.sp,
            color      = LocalSDKColors.current.textPrimary
        )
        if (isBlocked) {
            LimitReachedLabel(modifier = Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
internal fun ErrorText(message: String) {
    Text(
        text       = message,
        fontSize   = 12.sp,
        color      = Color(0xFFE12121),
        fontFamily = LocalSDKFonts.current.primary,
        fontWeight = FontWeight.Normal,
        modifier   = Modifier.padding(start = 16.dp, top = 2.dp)
    )
}