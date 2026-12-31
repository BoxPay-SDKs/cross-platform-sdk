package com.crossplatform.sdk.presentation.components

import android.content.BroadcastReceiver
import androidx.activity.ComponentDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.crossplatform.sdk.data.handler.CheckoutDetailsHandler
import com.crossplatform.sdk.fakes.initializeKamelApplicationContext
import com.crossplatform.sdk.presentation.theme.ProvideSDKFonts
import com.google.android.gms.auth.api.phone.SmsRetriever
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.jetbrains.compose.resources.PreviewContextConfigurationEffect
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

@OptIn(ExperimentalCoroutinesApi::class, ExperimentalMaterial3Api::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h900dp")
class NativeOtpBottomSheetTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private var isLoading by mutableStateOf(false)
    private var isOtpInvalid by mutableStateOf(false)
    private var cancels = 0
    private val submitted = mutableListOf<String>()
    private lateinit var sheetState: SheetState

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        CheckoutDetailsHandler.resetToDefault()
    }

    @After
    fun tearDown() {
        CheckoutDetailsHandler.resetToDefault()
        Dispatchers.resetMain()
    }

    private fun showSheet() {
        composeTestRule.setContent {
            initializeKamelApplicationContext(ApplicationProvider.getApplicationContext())
            CompositionLocalProvider(LocalInspectionMode provides true) {
                PreviewContextConfigurationEffect()
            }
            ProvideSDKFonts(currentLanguage = CheckoutDetailsHandler.checkoutDetails.localeCode) {
                sheetState = rememberModalBottomSheetState(
                    skipPartiallyExpanded = true,
                    confirmValueChange = { it != SheetValue.Hidden }
                )
                NativeOTPBottomSheet(
                    sheetState = sheetState,
                    onClickProceed = { submitted += it },
                    onClickUrl = {},
                    onClickCancel = { cancels++ },
                    onClickResend = {},
                    minOtpField = 6,
                    maxOtpField = 6,
                    cardBrand = "visa",
                    isOtpInvalid = isOtpInvalid,
                    isLoading = isLoading,
                    onPageTimerExpired = {},
                    issuerBankName = "Test Bank",
                    cardLast4 = "0000"
                )
            }
        }
        composeTestRule.waitForIdle()
    }

    private fun boxes() = composeTestRule.onAllNodes(hasSetTextAction())

    private fun typeOtp(code: String) {
        code.forEachIndexed { i, digit -> boxes()[i].performTextInput(digit.toString()) }
        composeTestRule.waitForIdle()
    }

    private fun setState(loading: Boolean, invalid: Boolean) {
        composeTestRule.runOnIdle {
            isLoading = loading
            isOtpInvalid = invalid
        }
        composeTestRule.waitForIdle()
    }

    private fun boxTexts() = boxes().fetchSemanticsNodes()
        .joinToString("") { it.config[SemanticsProperties.EditableText].text.ifEmpty { "_" } }

    private fun pressBack() {
        composeTestRule.runOnUiThread {
            (ShadowDialog.getLatestDialog() as ComponentDialog).onBackPressedDispatcher.onBackPressed()
        }
        composeTestRule.waitForIdle()
    }

    private fun smsReceivers(): List<BroadcastReceiver> =
        shadowOf(ApplicationProvider.getApplicationContext<android.app.Application>())
            .registeredReceivers
            .filter { it.intentFilter.hasAction(SmsRetriever.SMS_RETRIEVED_ACTION) }
            .map { it.broadcastReceiver }

    @Test
    fun `rejected OTP stays in the boxes next to the error`() {
        showSheet()
        typeOtp("123456")

        setState(loading = true, invalid = false)
        setState(loading = false, invalid = true)

        assertEquals("123456", boxTexts())
        composeTestRule.onNodeWithText("Invalid OTP", substring = true).assertExists()
    }

    @Test
    fun `SMS listener stays registered while the OTP is being checked`() {
        showSheet()
        val before = smsReceivers().single()

        setState(loading = true, invalid = false)

        assertSame(before, smsReceivers().single())
    }

    @Test
    fun `resend clears the rejected OTP and its error`() {
        showSheet()
        typeOtp("123456")
        setState(loading = true, invalid = false)
        setState(loading = false, invalid = true)

        composeTestRule.onNodeWithText("Resend OTP", substring = true)
            .performSemanticsAction(SemanticsActions.OnClick)
        composeTestRule.waitForIdle()

        assertEquals("______", boxTexts())
        composeTestRule.onAllNodesWithText("Invalid OTP", substring = true).assertCountEquals(0)
    }

    @Test
    fun `back press asks to cancel and keeps the sheet open`() {
        showSheet()

        pressBack()

        assertEquals(1, cancels)
        assertEquals(SheetValue.Expanded, sheetState.currentValue)
        boxes().assertCountEquals(6)
    }

    @Test
    fun `back press while loading keeps the sheet open without cancelling`() {
        showSheet()
        setState(loading = true, invalid = false)

        pressBack()

        assertEquals(0, cancels)
        assertEquals(SheetValue.Expanded, sheetState.currentValue)
        composeTestRule.onAllNodesWithText("Invalid OTP", substring = true).assertCountEquals(0)
    }
}
