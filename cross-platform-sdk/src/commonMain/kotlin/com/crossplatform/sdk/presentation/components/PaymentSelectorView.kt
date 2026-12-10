package com.crossplatform.sdk.presentation.components

import crossplatformsdk.cross_platform_sdk.generated.resources.chervon_down
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crossplatform.sdk.domain.model.SelectedPaymentMethod
import com.crossplatform.sdk.presentation.theme.LocalSDKColors
import com.crossplatform.sdk.presentation.theme.LocalSDKFonts
import com.crossplatform.sdk.presentation.toComposeColor
import crossplatformsdk.cross_platform_sdk.generated.resources.Res
import crossplatformsdk.cross_platform_sdk.generated.resources.extra_applied_as_surcharge
import crossplatformsdk.cross_platform_sdk.generated.resources.last_used_info
import crossplatformsdk.cross_platform_sdk.generated.resources.pay_cta
import io.kamel.image.KamelImage
import io.kamel.image.asyncPainterResource
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun PaymentSelectorView(
    providerList     : List<SelectedPaymentMethod>,
    onProceedForward : (instrumentType: String, instrumentValue: String, type: String) -> Unit,
    isLastUsed       : Boolean = false,
    buttonTextColor: String,
    buttonColor : String,
    drawableResource: DrawableResource,
    onClickRadio : (String) -> Unit,
    currencySymbol: String,
    amount: Double,
    ctaBorderRadius: Int,
    selectedId : String,
    isBoxPayPayButtonVisible: Boolean = true,
    surchargeFee : (SelectedPaymentMethod) -> Double? = { null },
    title : String? = null,
    icon : DrawableResource? = null,
    isExpanded : Boolean = true,
    setIsExpanded : () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .padding(start = 16.dp, end = 16.dp)
            .background(
                color =  LocalSDKColors.current.background,
                shape = RoundedCornerShape(12.dp)
            )
            .border(
                width = 1.dp,
                color = LocalSDKColors.current.divider,
                RoundedCornerShape(12.dp)
            )
    ) {
        // A title makes the list collapsible
        if (title != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { setIsExpanded() }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (icon != null) {
                    Image(
                        painter            = painterResource(icon),
                        contentDescription = null,
                        colorFilter        = ColorFilter.tint(LocalSDKColors.current.textSecondary),
                        modifier           = Modifier.padding(end = 12.dp).size(30.dp)
                    )
                }
                Text(
                    text       = title,
                    fontFamily = LocalSDKFonts.current.primary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize   = 14.sp,
                    color      = LocalSDKColors.current.textPrimary,
                    modifier   = Modifier.weight(1f)
                )
                Image(
                    painter            = painterResource(Res.drawable.chervon_down),
                    contentDescription = null,
                    colorFilter        = ColorFilter.tint(LocalSDKColors.current.textSecondary),
                    modifier           = Modifier
                        .size(width = 20.dp, height = 30.dp)
                        .rotate(if (isExpanded) 180f else 0f)
                )
            }
            if (isExpanded) {
                HorizontalDivider(color = LocalSDKColors.current.divider, thickness = 1.dp)
            }
        }
        if (title == null || isExpanded) providerList.forEachIndexed { index, provider ->
            PaymentSelector(
                id                  = provider.id,
                title               = provider.displayName,
                imageUrl            = provider.imageUrl,
                isSelected          = provider.id == selectedId,
                instrumentTypeValue = provider.instrumentType,
                isLastUsed          = isLastUsed && provider.isLastUsed == true,
                onPress             = {
                    onClickRadio(it)
                                      },
                onProceedForward    = { displayValue, instrumentValue ->
                    onProceedForward(displayValue, instrumentValue, provider.type)
                },
                brandColor          = buttonColor,
                buttonTextColor     = buttonTextColor,
                currencySymbol      = currencySymbol,
                amount              = amount,
                ctaBorderRadius     = ctaBorderRadius,
                drawableResource = drawableResource,
                isBoxPayPayButtonVisible = isBoxPayPayButtonVisible,
                surchargeFee = surchargeFee(provider)
            )
            if (index != providerList.lastIndex) {
                HorizontalDivider(
                    color     = LocalSDKColors.current.divider,
                    thickness = 1.dp
                )
            }
        }
    }
}

@Composable
internal fun PaymentSelector(
    id                 : String,
    title              : String,
    imageUrl           : String,
    isSelected         : Boolean,
    instrumentTypeValue: String,
    isLastUsed         : Boolean,
    onPress            : (String) -> Unit,
    onProceedForward   : (String, String) -> Unit,
    brandColor         : String,
    buttonTextColor    : String,
    currencySymbol     : String,
    amount             : Double,
    ctaBorderRadius    : Int,
    drawableResource: DrawableResource,
    surchargeFee : Double? = null,
    isBoxPayPayButtonVisible : Boolean = true
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onPress(id) }
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(
            modifier          = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // --- Icon ---
            KamelImage(
                resource              = asyncPainterResource(data = imageUrl),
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
                    Image(
                        painter = painterResource(drawableResource),
                        contentDescription = null,
                        modifier = Modifier.size(32.dp)
                    )
                }
            )

            // --- Title + Last Used Tag ---
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp)
            ) {
                Text(
                    text       = title,
                    fontFamily = LocalSDKFonts.current.primary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize   = 14.sp,
                    color      = LocalSDKColors.current.textSecondary,
                    maxLines   = 1,
                    overflow   = TextOverflow.Ellipsis
                )
                if (isLastUsed) {
                    Box(
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .border(0.5.dp, Color(0xFF1CA672), RoundedCornerShape(6.dp))
                            .background(Color(0x141CA672))
                            .padding(horizontal = 4.dp)
                    ) {
                        Text(
                            text       = stringResource(Res.string.last_used_info),
                            fontFamily = LocalSDKFonts.current.primary,
                            fontWeight = FontWeight.Medium,
                            fontSize   = 10.sp,
                            color      = Color(0xFF1CA672)
                        )
                    }
                }
                if (surchargeFee != null && surchargeFee != 0.0) {
                    Text(
                        text = stringResource(Res.string.extra_applied_as_surcharge, currencySymbol, surchargeFee),
                        fontSize = 14.sp,
                        fontFamily = LocalSDKFonts.current.primary,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = Color(0xFF32CD32)
                    )
                }
            }

            // --- Radio Button ---
            RadioButton(
                selected = isSelected,
                onClick  = { onPress(id) },
                colors   = RadioButtonDefaults.colors(
                    selectedColor   = brandColor.toComposeColor(),
                    unselectedColor = LocalSDKColors.current.textSecondary.copy(alpha = 0.45f)
                )
            )
        }

        // --- Pay Button (when selected) ---
        if (isSelected && isBoxPayPayButtonVisible) {
            Spacer(modifier = Modifier.height(10.dp))
            PayButton(
                modifier = Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(ctaBorderRadius.dp))
                    .background(brandColor.toComposeColor())
                    .clickable { onProceedForward(title, instrumentTypeValue) },
                amount = amount,
                currencySymbol = currencySymbol,
                text = stringResource(Res.string.pay_cta),
                buttonTextColor = buttonTextColor,
                isValid = true
            )
        }
    }
}