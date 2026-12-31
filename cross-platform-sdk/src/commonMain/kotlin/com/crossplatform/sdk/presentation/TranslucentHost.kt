package com.crossplatform.sdk.presentation

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * True when the checkout is hosted in a window the merchant app shows through.
 * Swipe to Pay then sits over the merchant app, with the checkout hidden until
 * the shopper asks for more options.
 */
internal val LocalTranslucentHost = staticCompositionLocalOf { false }
