package com.crossplatform.sdk.presentation.components

import crossplatformsdk.cross_platform_sdk.generated.resources.extra_applied_as_surcharge
import crossplatformsdk.cross_platform_sdk.generated.resources.chervon_down
import crossplatformsdk.cross_platform_sdk.generated.resources.cards_title
import androidx.compose.ui.draw.rotate
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.crossplatform.sdk.domain.model.SelectedPaymentMethod
import com.crossplatform.sdk.presentation.ChevronIcon
import com.crossplatform.sdk.presentation.screens.CheckboxItem
import com.crossplatform.sdk.presentation.theme.LocalSDKColors
import com.crossplatform.sdk.presentation.theme.LocalSDKFonts
import com.crossplatform.sdk.presentation.toComposeColor
import crossplatformsdk.cross_platform_sdk.generated.resources.Res
import crossplatformsdk.cross_platform_sdk.generated.resources.add_icon
import crossplatformsdk.cross_platform_sdk.generated.resources.add_new_card_cta
import crossplatformsdk.cross_platform_sdk.generated.resources.ic_card
import crossplatformsdk.cross_platform_sdk.generated.resources.ic_edit
import crossplatformsdk.cross_platform_sdk.generated.resources.ic_trash
import crossplatformsdk.cross_platform_sdk.generated.resources.pay_cta
import crossplatformsdk.cross_platform_sdk.generated.resources.set_up_si_instructions
import io.kamel.image.KamelImage
import io.kamel.image.asyncPainterResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SavedCardComponent(
    savedCards : List<SelectedPaymentMethod>,
    onProceedForward : (instrumentRef : String, isSICheckboxChecked : Boolean) -> Unit,
    onClickAddCard : () -> Unit,
    buttonTextColor : String,
    buttonColor : String,
    currencySymbol: String,
    amount: Double,
    ctaBorderRadius : Int,
    isSICheckboxChecked: Boolean,
    isSICheckboxEnabled : Boolean,
    onClickDeleteCard: (String, String) -> Unit,
    onClickRadio : () -> Unit,
    isBoxPayPayButtonVisible : Boolean = true,
    onClickEditCard: (instrumentRef : String, nickName : String, cardNumber : String) -> Unit,
    isCollapsible : Boolean = false,
    isExpanded : Boolean = true,
    setIsExpanded : () -> Unit = {},
    onSelectedCardChange : (String) -> Unit = {},
    surchargeFee : (SelectedPaymentMethod) -> Double? = { null }
) {
    val selectedId = remember {
        mutableStateOf("")
    }
    val isContentVisible = !isCollapsible || isExpanded
    LaunchedEffect(isContentVisible) {
        if (!isContentVisible) {
            selectedId.value = ""
            onSelectedCardChange("")
        }
    }
    Column(modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp)
        .background(
            color        = LocalSDKColors.current.background,
            shape        = RoundedCornerShape(12.dp)
        )
        .border(
            width = 1.dp,
            color = LocalSDKColors.current.divider,
            RoundedCornerShape(12.dp)
        )
    ) {
        if (isCollapsible) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { setIsExpanded() }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter            = painterResource(Res.drawable.ic_card),
                    contentDescription = null,
                    modifier           = Modifier.size(32.dp)
                )
                Text(
                    text       = stringResource(Res.string.cards_title),
                    fontSize   = 14.sp,
                    fontFamily = LocalSDKFonts.current.primary,
                    fontWeight = FontWeight.SemiBold,
                    color      = LocalSDKColors.current.textPrimary,
                    modifier   = Modifier.padding(start = 12.dp)
                )
                Spacer(modifier = Modifier.weight(1f))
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
        if (isContentVisible) {
            savedCards.forEach { card ->
                SavedCardRow(
                    id                  = card.id,
                    nickName            = card.displayName,
                    displayName          = card.displayValue,
                    imageUrl            = card.imageUrl,
                    isSelected          = card.id == selectedId.value,
                    instrumentTypeValue = card.instrumentType,
                    onPress             = {
                        selectedId.value = it
                        onSelectedCardChange(it)
                        onClickRadio()
                    },
                    onProceedForward    = onProceedForward,
                    brandColor          = buttonColor,
                    currencySymbol      = currencySymbol,
                    amount              = amount,
                    onClickDeleteCard = onClickDeleteCard,
                    buttonColor = buttonColor,
                    buttonTextColor = buttonTextColor,
                    ctaBorderRadius = ctaBorderRadius,
                    isSICheckboxChecked = isSICheckboxChecked,
                    isSICheckboxEnabled  = isSICheckboxEnabled,
                    isBoxPayPayButtonVisible = isBoxPayPayButtonVisible,
                    onClickEditCard = onClickEditCard,
                    surchargeFee = surchargeFee(card)
                )
                HorizontalDivider(color = LocalSDKColors.current.divider, thickness = 1.dp, modifier = Modifier.padding(horizontal = 12.dp))
            }

            // Add new card row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onClickAddCard() }
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment     = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter            = painterResource(Res.drawable.add_icon),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(buttonColor.toComposeColor()),
                        modifier           = Modifier
                            .size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text       = stringResource(Res.string.add_new_card_cta),
                        fontSize   = 14.sp,
                        fontFamily = LocalSDKFonts.current.primary,
                        fontWeight = FontWeight.SemiBold,
                        color      = buttonColor.toComposeColor()
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    ChevronIcon()
                }
            }
        }
    }
}


@Composable
private fun SavedCardRow(
    id                  : String,
    nickName            : String,
    displayName          : String,
    imageUrl            : String,
    isSelected          : Boolean,
    instrumentTypeValue : String,
    onPress             : (String) -> Unit,
    onProceedForward    : (String, Boolean) -> Unit,
    brandColor          : String,
    currencySymbol      : String,
    amount              : Double,
    buttonTextColor : String,
    buttonColor : String,
    ctaBorderRadius : Int,
    isSICheckboxChecked: Boolean,
    isSICheckboxEnabled : Boolean,
    onClickDeleteCard : (String, String) -> Unit,
    isBoxPayPayButtonVisible: Boolean,
    onClickEditCard:(String, String, String) -> Unit,
    surchargeFee : Double?
) {
    var isSICheckBoxChecked by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                color        = if (isSelected) Color(0xFFEDF8F4) else LocalSDKColors.current.background,
                shape        = RoundedCornerShape(12.dp)
            )
            .clickable { onPress(id) }
            .padding(vertical = 16.dp, horizontal = 12.dp)
    ) {
        // Card info row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier          = Modifier.fillMaxWidth()
        ) {
            // Card network logo
            KamelImage(
                resource              = asyncPainterResource(data = imageUrl),
                contentDescription = "Saved Card",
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
                        painter = painterResource(Res.drawable.ic_card),
                        contentDescription = null,
                        modifier = Modifier.size(32.dp)
                    )
                }
            )

            Column(
                modifier = Modifier
                    .padding(start = 12.dp)
                    .weight(1f)
            ) {
                if (nickName.isNotEmpty()) {
                    Text(
                        text       = nickName,
                        fontFamily = LocalSDKFonts.current.primary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize   = 12.sp,
                        color      = LocalSDKColors.current.textSecondary,
                        maxLines   = 1,
                        overflow   = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text       = buildAnnotatedString {
                        append(
                            AnnotatedString(
                                text = "**** ${displayName.takeLast(4)} | ",
                                spanStyle = SpanStyle(
                                    color = LocalSDKColors.current.textSecondary,
                                )
                            )
                        )
                        append(
                            AnnotatedString(
                                text = "CVV Less",
                                spanStyle = SpanStyle(
                                    color = Color(0xFF1ca672),
                                )
                            )
                        )
                    },
                    fontFamily = LocalSDKFonts.current.primary,
                    fontWeight = FontWeight.Normal,
                    fontSize   = 12.sp,
                    maxLines   = 1,
                    overflow   = TextOverflow.Ellipsis
                )
                if (surchargeFee != null) {
                    Text(
                        text       = stringResource(Res.string.extra_applied_as_surcharge, currencySymbol, surchargeFee),
                        fontFamily = LocalSDKFonts.current.primary,
                        fontWeight = FontWeight.Medium,
                        fontSize   = 14.sp,
                        color      = Color(0xFF32CD32)
                    )
                }
            }

            RadioButton(
                selected = isSelected,
                onClick  = {
                    isSICheckBoxChecked = false
                    onPress(id)
                },
                colors   = RadioButtonDefaults.colors(
                    selectedColor   = brandColor.toComposeColor(),
                    unselectedColor = Color(0x7301010A)
                )
            )
            Image(
                painter            = painterResource(Res.drawable.ic_edit),
                contentDescription = null,
                colorFilter        = ColorFilter.tint(buttonColor.toComposeColor()),
                modifier           = Modifier
                    .padding(end = 4.dp)
                    .size(32.dp)
                    .clickable { onClickEditCard(id, nickName, displayName) }
            )
            Image(
                painter            = painterResource(Res.drawable.ic_trash),
                contentDescription = null,
                colorFilter = ColorFilter.tint(buttonColor.toComposeColor()),
                modifier           = Modifier
                    .size(32.dp)
                    .clickable{
                        onClickDeleteCard(id, displayName)
                    }
            )
        }

        // SI Checkbox
        val showSI = (isSICheckboxChecked || isSICheckboxEnabled) && isSelected
        if (showSI) {
            Row(
                modifier          = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CheckboxItem(
                    isChecked   = isSICheckBoxChecked,
                    buttonColor = buttonColor,
                    onClick     = { isSICheckBoxChecked = !isSICheckBoxChecked }
                )
                Text(
                    text       = stringResource(Res.string.set_up_si_instructions),
                    fontFamily = LocalSDKFonts.current.primary,
                    fontWeight = FontWeight.Normal,
                    fontSize   = 14.sp,
                    color      = LocalSDKColors.current.textPrimary,
                    modifier   = Modifier.padding(start = 6.dp)
                )
            }
        }

        // Pay button
        if (isSelected && isBoxPayPayButtonVisible) {
            PayButton(
                text = stringResource(Res.string.pay_cta),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
                    .clickable{
                        onProceedForward(instrumentTypeValue, isSICheckBoxChecked)
                    }
                    .background(brandColor.toComposeColor(), RoundedCornerShape(ctaBorderRadius.dp)),
                amount = amount,
                currencySymbol = currencySymbol,
                isValid = true,
                buttonTextColor = buttonTextColor
            )
        }
    }
}