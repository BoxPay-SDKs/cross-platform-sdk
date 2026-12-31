package com.crossplatform.sdk.presentation.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.crossplatform.sdk.domain.model.MainScreenModel
import com.crossplatform.sdk.domain.model.SelectedPaymentMethod
import com.crossplatform.sdk.domain.model.SurchargeModel
import crossplatformsdk.cross_platform_sdk.generated.resources.Res
import crossplatformsdk.cross_platform_sdk.generated.resources.bnpl_title
import crossplatformsdk.cross_platform_sdk.generated.resources.cards_title
import crossplatformsdk.cross_platform_sdk.generated.resources.emi_title
import crossplatformsdk.cross_platform_sdk.generated.resources.ic_bnpl
import crossplatformsdk.cross_platform_sdk.generated.resources.ic_card
import crossplatformsdk.cross_platform_sdk.generated.resources.ic_emi
import crossplatformsdk.cross_platform_sdk.generated.resources.ic_netbanking
import crossplatformsdk.cross_platform_sdk.generated.resources.ic_qr
import crossplatformsdk.cross_platform_sdk.generated.resources.ic_wallet
import crossplatformsdk.cross_platform_sdk.generated.resources.net_banking_title
import crossplatformsdk.cross_platform_sdk.generated.resources.wallet_title
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun MorePaymentMethods(
    methodFlags: MainScreenModel.MethodFlags,
    onNavigateToCard: () -> Unit,
    onNavigateToWallet: () -> Unit,
    onNavigateToNetBanking: () -> Unit,
    onNavigateToEmi: () -> Unit,
    onNavigateToBNPL: () -> Unit,
    onNavigateToAdditionalMethods : (instrumentType : String) -> Unit,
    savedCardsList : List<SelectedPaymentMethod>,
    surchargeList : List<SurchargeModel>,
    currencySymbol : String,
    walletList : List<SelectedPaymentMethod>,
    netBankingList : List<SelectedPaymentMethod>,
    bnplList : List<SelectedPaymentMethod>,
    amount : Double,
    buttonColor : String,
    buttonTextColor : String,
    ctaBorderRadius : Int,
    onProceedForward : (instrumentType: String, instrumentValue: String, type: String) -> Unit,
    setSelectedPaymentMethod: (String) -> Unit,
    setSelectedPaymentNetwork: (String) -> Unit,
    blockedMethods: Set<String> = emptySet(),
    expandedMethod: String = ""
) {
    val isWalletVisible = expandedMethod == "wallet"
    val isNetBankingVisible = expandedMethod == "netbanking"
    val isBNPLVisible = expandedMethod == "buynowpaylater"
    val walletRotation by animateFloatAsState(
        targetValue = if (isWalletVisible) 180f else 0f,
        label       = "chevron"
    )
    val bankRotation by animateFloatAsState(
        targetValue = if (isNetBankingVisible) 180f else 0f,
        label       = "chevron"
    )
    val bnplRotation by animateFloatAsState(
        targetValue = if (isBNPLVisible) 180f else 0f,
        label       = "chevron"
    )
    val selectedWalletId = remember {
        mutableStateOf("")
    }
    val selectedBankId = remember {
        mutableStateOf("")
    }
    val selectedBnplId = remember {
        mutableStateOf("")
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if(methodFlags.isCardsVisible && savedCardsList.isEmpty()) {
            MorePaymentContainer(
                title = stringResource(Res.string.cards_title),
                image = Res.drawable.ic_card,
                onClick = onNavigateToCard,
                surchargeFee = surchargeList.find { it.applicableOn.lowercase() == "card" }?.amount,
                currencySymbol = currencySymbol
            )
        }
        if(methodFlags.isWalletVisible) {
            BlockedMethodWrapper(isBlocked = "wallet" in blockedMethods) {
                ExpandablePaymentSection(
                title = stringResource(Res.string.wallet_title),
                isBlocked = "wallet" in blockedMethods,
                image = Res.drawable.ic_wallet,
                onViewMore = onNavigateToWallet,
                surchargeList = surchargeList,
                currencySymbol = currencySymbol,
                providerList = walletList,
                amount = amount,
                selectedId = selectedWalletId.value,
                buttonTextColor = buttonTextColor,
                buttonColor = buttonColor,
                ctaBorderRadius = ctaBorderRadius,
                onClickRadio = {id , name ->
                    setSelectedPaymentNetwork(name)
                    selectedWalletId.value = id
                },
                onProceedForward = onProceedForward,
                rotate = walletRotation,
                isExpanded = isWalletVisible,
                setIsExpanded = {
                    selectedWalletId.value = ""
                    selectedBankId.value = ""
                    selectedBnplId.value = ""
                    setSelectedPaymentMethod(if (isWalletVisible) "" else "wallet")
                }
            )
            }
        }
        if(methodFlags.isNetBankingVisible) {
            BlockedMethodWrapper(isBlocked = "netbanking" in blockedMethods) {
                ExpandablePaymentSection(
                title = stringResource(Res.string.net_banking_title),
                isBlocked = "netbanking" in blockedMethods,
                image = Res.drawable.ic_netbanking,
                onViewMore = onNavigateToNetBanking,
                surchargeList = surchargeList,
                currencySymbol = currencySymbol,
                providerList = netBankingList,
                amount = amount,
                selectedId = selectedBankId.value,
                buttonTextColor = buttonTextColor,
                buttonColor = buttonColor,
                ctaBorderRadius = ctaBorderRadius,
                onClickRadio = {id , name ->
                    setSelectedPaymentNetwork(name)
                    selectedBankId.value = id
                },
                onProceedForward = onProceedForward,
                rotate = bankRotation,
                isExpanded = isNetBankingVisible,
                setIsExpanded = {
                    selectedWalletId.value = ""
                    selectedBankId.value = ""
                    selectedBnplId.value = ""
                    setSelectedPaymentMethod(if (isNetBankingVisible) "" else "netbanking")
                }
            )
            }
        }
        if (methodFlags.isEMIVisible) {
            BlockedMethodWrapper(isBlocked = "emi" in blockedMethods) {
                MorePaymentContainer(
                title = stringResource(Res.string.emi_title),
                isBlocked = "emi" in blockedMethods,
                image = Res.drawable.ic_emi,
                onClick = onNavigateToEmi,
                surchargeFee = surchargeList.find { it.applicableOn.lowercase() == "emi" }?.amount,
                currencySymbol = currencySymbol
            )
            }
        }
        if(methodFlags.isBNPLVisible){
            BlockedMethodWrapper(isBlocked = "buynowpaylater" in blockedMethods) {
                ExpandablePaymentSection(
                title = stringResource(Res.string.bnpl_title),
                isBlocked = "buynowpaylater" in blockedMethods,
                image = Res.drawable.ic_bnpl,
                onViewMore = onNavigateToBNPL,
                surchargeList = surchargeList,
                currencySymbol = currencySymbol,
                providerList = bnplList,
                amount = amount,
                selectedId = selectedBnplId.value,
                buttonTextColor = buttonTextColor,
                buttonColor = buttonColor,
                ctaBorderRadius = ctaBorderRadius,
                onClickRadio = {id , name ->
                    setSelectedPaymentNetwork(name)
                    selectedBnplId.value = id
                },
                onProceedForward = onProceedForward,
                rotate = bnplRotation,
                isExpanded = isBNPLVisible,
                setIsExpanded = {
                    selectedWalletId.value = ""
                    selectedBankId.value = ""
                    selectedBnplId.value = ""
                    setSelectedPaymentMethod(if (isBNPLVisible) "" else "buynowpaylater")
                }
            )
            }
        }
        methodFlags.additionalPaymentMethods.map {
            val method = it.instrumentTypeValue.substringBefore('/')
            val isBlocked = method in blockedMethods
            BlockedMethodWrapper(isBlocked = isBlocked) {
                MorePaymentContainer(
                    title = it.title,
                    isBlocked = isBlocked,
                    image = Res.drawable.ic_qr,  // only drawn when there is no logo
                    logoUrl = it.iconUrl,
                    onClick = {
                        selectedBankId.value = ""
                        selectedBnplId.value = ""
                        selectedWalletId.value = ""
                        setSelectedPaymentMethod(method)
                        onNavigateToAdditionalMethods(it.instrumentTypeValue)
                    },
                    currencySymbol = currencySymbol,
                    surchargeFee = surchargeList.find { fee -> fee.applicableOn.equals(method, ignoreCase = true) }?.amount
                )
            }
        }
    }
}