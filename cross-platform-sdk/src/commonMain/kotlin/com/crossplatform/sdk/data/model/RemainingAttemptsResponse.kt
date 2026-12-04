package com.crossplatform.sdk.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One entry of `GET {token}/retry-policy/remaining` (the API returns a JSON array of these).
 */
@Serializable
internal data class RemainingAttempt(
    @SerialName("methodType") val methodType: String,
    @SerialName("remainingAttempts") val remainingAttempts: Int = 0,
    @SerialName("blocked") val blocked: Boolean = false
) {
    val isExhausted: Boolean get() = blocked || remainingAttempts <= 0
}
