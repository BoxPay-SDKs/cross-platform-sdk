package com.crossplatform.sdk.presentation.components

import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.crossplatform.sdk.fakes.initializeKamelApplicationContext
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.AnnotatedString
import org.jetbrains.compose.resources.PreviewContextConfigurationEffect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CopyQrTextTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private var copied: String? = null

    private val clipboard = object : ClipboardManager {
        override fun setText(annotatedString: AnnotatedString) {
            copied = annotatedString.text
        }

        override fun getText(): AnnotatedString? = copied?.let { AnnotatedString(it) }
    }

    // Longer than the two lines shown on screen
    private val pixCode = "00020101021226850014br.gov.bcb.pix2563" + "0123456789".repeat(20) + "6304ABCD"

    private fun show() {
        composeTestRule.setContent {
            initializeKamelApplicationContext(ApplicationProvider.getApplicationContext())
            CompositionLocalProvider(LocalInspectionMode provides true) {
                PreviewContextConfigurationEffect()
            }
            CompositionLocalProvider(LocalClipboardManager provides clipboard) {
                CopyQrText(qrText = pixCode, buttonColor = "#000000", borderRadius = 8)
            }
        }
    }

    @Test
    fun copiesNothingUntilAsked() {
        show()

        composeTestRule.onNodeWithText("Copy code").assertExists()
        assertNull(copied)
    }

    @Test
    fun copiesTheWholeCodeAndConfirms() {
        show()

        composeTestRule.onNodeWithText("Copy code").performClick()

        assertEquals(pixCode, copied)
        composeTestRule.onNodeWithText("Code copied").assertExists()
    }
}
