package com.crossplatform.sdk.presentation.navigation

import androidx.activity.ComponentDialog
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ApplicationProvider
import com.crossplatform.sdk.data.ApiResponse
import com.crossplatform.sdk.data.handler.CheckoutDetailsHandler
import com.crossplatform.sdk.data.handler.SDKPaymentResponseHandler
import com.crossplatform.sdk.data.model.CheckoutTheme
import com.crossplatform.sdk.data.model.Configs
import com.crossplatform.sdk.data.model.DeliveryAddress
import com.crossplatform.sdk.data.model.MerchantDetails
import com.crossplatform.sdk.data.model.Money
import com.crossplatform.sdk.data.model.PaymentContext
import com.crossplatform.sdk.data.model.PaymentDetails
import com.crossplatform.sdk.data.model.PaymentMethod
import com.crossplatform.sdk.data.model.RecommendedInstrumentsResponse
import com.crossplatform.sdk.data.model.SessionDetails
import com.crossplatform.sdk.data.model.Shopper
import com.crossplatform.sdk.fakes.FakeMainScreenRepo
import com.crossplatform.sdk.fakes.TestBoxPayCheckout
import com.crossplatform.sdk.fakes.initializeKamelApplicationContext
import com.crossplatform.sdk.presentation.LocalTranslucentHost
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.jetbrains.compose.resources.PreviewContextConfigurationEffect
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

/** Swipe to Pay over the merchant app: what the shopper sees and what the merchant is told. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h900dp")
class SwipeToPayOverlayTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val mainScreenRepo = FakeMainScreenRepo()
    private var responses = 0
    private lateinit var backPressedDispatcher: OnBackPressedDispatcher

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        CheckoutDetailsHandler.resetToDefault()
        mainScreenRepo.surchargeResult = ApiResponse.Error(message = "no surcharge")
        SDKPaymentResponseHandler.set { responses++ }
    }

    @After
    fun tearDown() {
        SDKPaymentResponseHandler.set {}
        CheckoutDetailsHandler.resetToDefault()
        Dispatchers.resetMain()
    }

    private fun session() = SessionDetails(
        configs = Configs(
            paymentMethods = listOf(PaymentMethod(id = "card_1", type = "Card", brand = "Card")),
            enabledFields = emptyList(),
        ),
        paymentDetails = PaymentDetails(
            context = PaymentContext(countryCode = "IN", localeCode = "en-IN"),
            money = Money(currencySymbol = "\u20b9", currencyCode = "INR", amount = 499.0),
            shopper = Shopper(
                firstName = "Jane", lastName = "Doe", email = "jane@example.com",
                uniqueReference = "shopper_1", deliveryAddress = DeliveryAddress(countryCode = "IN"),
            ),
            subscriptionDetails = null,
            order = null,
        ),
        merchantDetails = MerchantDetails(
            merchantName = "Test Merchant", merchantLogo = null,
            checkoutTheme = CheckoutTheme(
                primaryButtonColor = "#000000", buttonTextColor = "#FFFFFF", headerColor = "#000000",
                headerTextColor = "#FFFFFF", focusedTextInputBorderColor = "#CCCCCC",
                unfocusedTextInputBorderColor = "#DDDDDD", payButtonFontSize = "16", font = "Inter",
                payButtonBorderRadius = "8",
            ),
            customFields = emptyList(),
        ),
        sessionExpiryTimestamp = "", status = "NOACTION",
        lastPaidAtTimestamp = null, lastTransactionId = null, lastTransactionDetails = null,
    )

    private fun showCheckout(translucent: Boolean = true, hasSavedCard: Boolean = true, isLoading: Boolean = false) {
        mainScreenRepo.sessionDetailsResult =
            if (isLoading) ApiResponse.Loading else ApiResponse.Success(session(), responseCode = 200)
        mainScreenRepo.recommendedInstrumentsResult = ApiResponse.Success(
            if (hasSavedCard) listOf(
                RecommendedInstrumentsResponse(
                    type = "Card", brand = "VISA", instrumentRef = "ref_1",
                    displayValue = "test card", logoUrl = null, cardNickName = "My Card",
                )
            ) else emptyList(),
            responseCode = 200,
        )
        composeTestRule.setContent {
            initializeKamelApplicationContext(ApplicationProvider.getApplicationContext())
            CompositionLocalProvider(LocalInspectionMode provides true) {
                PreviewContextConfigurationEffect()
            }
            backPressedDispatcher = LocalOnBackPressedDispatcherOwner.current!!.onBackPressedDispatcher
            CompositionLocalProvider(LocalTranslucentHost provides translucent) {
                TestBoxPayCheckout(token = "test_token", shopperToken = "shopper", mainScreenRepo = mainScreenRepo)
            }
        }
        composeTestRule.waitForIdle()
    }

    private fun click(text: String) {
        composeTestRule.onNodeWithText(text, ignoreCase = true).performSemanticsAction(SemanticsActions.OnClick)
        composeTestRule.waitForIdle()
    }

    private fun closeSheet() {
        composeTestRule.onNodeWithContentDescription("Close").performSemanticsAction(SemanticsActions.OnClick)
        composeTestRule.waitForIdle()
    }

    private fun assertSheetShown(shown: Boolean) {
        val node = composeTestRule.onNodeWithText("More Options", ignoreCase = true)
        if (shown) node.assertExists() else node.assertDoesNotExist()
    }

    @Test
    fun `closing the sheet over the merchant app ends the checkout once`() {
        showCheckout()
        assertSheetShown(true)

        closeSheet()

        assertEquals(1, responses)
        assertSheetShown(false)
    }

    @Test
    fun `back press over the merchant app ends the checkout`() {
        showCheckout()

        composeTestRule.runOnUiThread {
            (ShadowDialog.getLatestDialog() as ComponentDialog).onBackPressedDispatcher.onBackPressed()
        }
        composeTestRule.waitForIdle()

        assertEquals(1, responses)
    }

    @Test
    fun `more options reveals the checkout without ending it`() {
        showCheckout()

        click("More Options")

        assertEquals(0, responses)
        assertSheetShown(false)
    }

    @Test
    fun `a single payment method does not open on top of the sheet`() {
        showCheckout()

        composeTestRule.onNodeWithText("Pay via Card").assertDoesNotExist()
        composeTestRule.onNodeWithText("Exit checkout?").assertDoesNotExist()
    }

    @Test
    fun `an opaque host keeps the checkout open when the sheet is closed`() {
        showCheckout(translucent = false)

        closeSheet()

        assertEquals(0, responses)
    }

    @Test
    fun `the checkout is shown when there is nothing to swipe`() {
        showCheckout(hasSavedCard = false)

        assertSheetShown(false)
    }

    @Test
    fun `back press while the loader is up ends the checkout`() {
        showCheckout(isLoading = true)
        assertSheetShown(false)

        composeTestRule.runOnUiThread { backPressedDispatcher.onBackPressed() }
        composeTestRule.waitForIdle()

        assertEquals(1, responses)
    }
}
