package com.crossplatform

import platform.Foundation.NSBundle
import platform.Foundation.NSLog

/** The strict check is off so a missing key can't crash the host app; say so instead. */
internal fun warnIfHighRefreshRateKeyMissing() {
    if (NSBundle.mainBundle.objectForInfoDictionaryKey("CADisableMinimumFrameDurationOnPhone") == null) {
        NSLog("BoxPay: add CADisableMinimumFrameDurationOnPhone = true to Info.plist to allow high refresh rates.")
    }
}
