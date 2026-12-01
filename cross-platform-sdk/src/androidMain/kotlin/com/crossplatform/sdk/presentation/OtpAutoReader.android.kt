package com.crossplatform.sdk.presentation

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.google.android.gms.auth.api.phone.SmsRetriever
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Status

/**
 * Play Services SMS User Consent API. No RECEIVE_SMS permission needed —
 * the user gets a one-time system dialog the moment a matching SMS arrives,
 * and we only get the message body after they tap Allow.
 *
 * Gradle: implementation("com.google.android.gms:play-services-auth:21.2.0")
 * in the androidMain source set.
 */
@Composable
actual fun rememberOtpAutoReader(
    expectedLength: Int,
    minLength: Int,
    onOtpReceived: (String) -> Unit
): OtpAutoReaderHandle {
    val context = LocalContext.current
    val currentOnOtpReceived by rememberUpdatedState(onOtpReceived)
    val currentExpectedLength by rememberUpdatedState(expectedLength)
    val currentMinLength by rememberUpdatedState(minLength)

    // Lets the launcher callback re-arm the listener (assigned by the handle below).
    val rearm = remember { arrayOf<(() -> Unit)?>(null) }

    val consentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val message = result.data
                ?.getStringExtra(SmsRetriever.EXTRA_SMS_MESSAGE)
                .orEmpty()
            extractOtpDigits(message, currentExpectedLength, currentMinLength)?.let(currentOnOtpReceived)
        }
        // The consent session ends after one SMS whether the user allowed or denied.
        // Re-arm so the NEXT OTP (e.g. after "Resend OTP") asks for consent again.
        // Note: the SMS that was just denied can't be prompted for again.
        if (result.resultCode != Activity.RESULT_OK) rearm[0]?.invoke()
    }

    return remember {
        object : OtpAutoReaderHandle {
            private var receiver: BroadcastReceiver? = null

            init { rearm[0] = { start() } }

            override fun start() {
                stop()

                val newReceiver = object : BroadcastReceiver() {
                    override fun onReceive(ctx: Context?, intent: Intent?) {
                        if (intent?.action != SmsRetriever.SMS_RETRIEVED_ACTION) return
                        val extras = intent.extras ?: return
                        val status = extras.get(SmsRetriever.EXTRA_STATUS) as? Status ?: return

                        when (status.statusCode) {
                            CommonStatusCodes.SUCCESS -> {
                                val consentIntent =
                                    extras.getParcelable<Intent>(SmsRetriever.EXTRA_CONSENT_INTENT)
                                consentIntent?.let {
                                    runCatching { consentLauncher.launch(it) }
                                        .onFailure { e -> Log.w("OtpAutoReader", "consent launch failed", e) }
                                }
                            }
                            CommonStatusCodes.TIMEOUT -> { /* 5-min window elapsed, nothing matched */ }
                        }
                    }
                }

                // The broadcast is sent by Google Play Services (another app), so the
                // receiver MUST be exported. RECEIVER_NOT_EXPORTED silently drops it on
                // Android 13+. SEND_PERMISSION restricts senders to Play Services only.
                val filter = IntentFilter(SmsRetriever.SMS_RETRIEVED_ACTION)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    context.registerReceiver(
                        newReceiver, filter, SmsRetriever.SEND_PERMISSION, null,
                        Context.RECEIVER_EXPORTED
                    )
                } else {
                    context.registerReceiver(newReceiver, filter, SmsRetriever.SEND_PERMISSION, null)
                }
                receiver = newReceiver

                // Start the consent session only after the receiver is registered.
                SmsRetriever.getClient(context)
                    .startSmsUserConsent(null)
                    .addOnFailureListener { Log.w("OtpAutoReader", "startSmsUserConsent failed", it) }
            }

            override fun stop() {
                receiver?.let {
                    runCatching { context.unregisterReceiver(it) }
                }
                receiver = null
            }
        }
    }
}