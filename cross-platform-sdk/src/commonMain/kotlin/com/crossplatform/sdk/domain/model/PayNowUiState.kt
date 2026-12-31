package com.crossplatform.sdk.domain.model

internal sealed interface PayNowUiState {
    data class Ready(
        val qrImage: String,
        val totalSeconds: Int,
        val qrText: String? = null
    ) : PayNowUiState
    data object Expired : PayNowUiState
}