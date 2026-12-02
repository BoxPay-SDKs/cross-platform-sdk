package com.crossplatform.sdk.presentation.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crossplatform.sdk.presentation.ChevronIcon
import com.crossplatform.sdk.presentation.theme.LocalSDKColors
import com.crossplatform.sdk.presentation.theme.LocalSDKFonts
import io.kamel.image.KamelImage
import io.kamel.image.asyncPainterResource
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import com.crossplatform.sdk.presentation.theme.LocalSDKColors

@Composable
internal fun MorePaymentContainer(
    title: String,
    image: DrawableResource? = null,
    logoUrl : String? = null,
    surchargeFee: Double? = null,
    onClick : () -> Unit,
    currencySymbol : String,
    isBlocked : Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(
                width = 1.dp,
                color = LocalSDKColors.current.divider,
                RoundedCornerShape(12.dp)
            )
            .background(LocalSDKColors.current.background)
            .padding(start = 16.dp, bottom = 10.dp, top = 10.dp, end = 8.dp)
            .clickable{
                onClick()
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Payment Method Icon
        if(logoUrl.isNullOrEmpty()) {
            Image(
                painter = painterResource(image!!),
                contentDescription = title,
                modifier = Modifier
                    .size(32.dp)
                    .then(
                        if (title == "EMI") Modifier.scale(scaleX = -1f, scaleY = 1f)
                        else Modifier
                    )
            )
        } else {
            KamelImage(
                resource              = asyncPainterResource(data = logoUrl),
                contentDescription = title,
                modifier           = Modifier.size(32.dp),
                onLoading = {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .background(
                                color = LocalSDKColors.current.divider,
                                RoundedCornerShape(12.dp)
                            )
                    )
                },
                onFailure = {

                }
            )
        }

        // Title + Surcharge
        Column(
            modifier = Modifier.padding(start = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text     = title,
                    fontSize = 14.sp,
                    fontFamily = LocalSDKFonts.current.primary,
                    fontWeight = FontWeight.Medium,
                    color    = LocalSDKColors.current.textPrimary
                )
                if (isBlocked) {
                    LimitReachedLabel(modifier = Modifier.padding(start = 8.dp))
                }
            }
//            if (surchargeFee != 0.0 && surchargeFee != null) {
//                Text(
//                    text       = buildAnnotatedString {
//                        append(currencySymbol)
//                        append(" $surchargeFee extra applied as surcharge")
//                    },
//                    fontSize   = 14.sp,
//                    fontFamily = LocalSDKFonts.current.primary,
//                    fontWeight = FontWeight.Medium,
//                    maxLines = 1,
//                    overflow = TextOverflow.Ellipsis,
//                    color      = Color(0xFF32CD32)
//                )
//            }
        }

        // Chevron
        Spacer(modifier = Modifier.weight(1f))
        ChevronIcon()
    }
}