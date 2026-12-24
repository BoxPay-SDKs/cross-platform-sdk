package com.crossplatform.sdk.presentation.screens

import android.app.Activity
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.affirm.android.Affirm
import com.affirm.android.model.CardDetails
import com.affirm.android.model.Checkout
import com.crossplatform.sdk.data.ApiResponse
import com.crossplatform.sdk.data.handler.CheckoutDetailsHandler
import com.crossplatform.sdk.data.model.CheckoutTheme
import com.crossplatform.sdk.data.model.Configs
import com.crossplatform.sdk.data.model.DeliveryAddress
import com.crossplatform.sdk.data.model.FetchSurchargeResponse
import com.crossplatform.sdk.data.model.MerchantDetails
import com.crossplatform.sdk.data.model.Money
import com.crossplatform.sdk.data.model.PaymentContext
import com.crossplatform.sdk.data.model.PaymentDetails
import com.crossplatform.sdk.data.model.PaymentMethod
import com.crossplatform.sdk.data.model.SessionDetails
import com.crossplatform.sdk.data.model.Shopper
import com.crossplatform.sdk.fakes.FakeCallUIAnalyticsRepo
import com.crossplatform.sdk.fakes.FakeCardScreenRepo
import com.crossplatform.sdk.fakes.FakeFetchStatusRepo
import com.crossplatform.sdk.fakes.FakeInstantOfferRepo
import com.crossplatform.sdk.fakes.FakeMainScreenRepo
import com.crossplatform.sdk.fakes.FakeOtherPaymentMethodRepo
import com.crossplatform.sdk.fakes.initializeKamelApplicationContext
import com.crossplatform.sdk.payments.AffirmSDK
import com.crossplatform.sdk.presentation.theme.ProvideSDKFonts
import com.crossplatform.sdk.presentation.viewmodel.MainScreenViewModel
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.runs
import io.mockk.unmockkStatic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import org.jetbrains.compose.resources.PreviewContextConfigurationEffect
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Affirm express checkout on [MainScreen], from the button to the payment
 * request. The real screen, handler and AffirmSDK run; only Affirm's static
 * entry points are mocked.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AffirmExpressCheckoutTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val mainScreenRepo = FakeMainScreenRepo()
    private val otherPaymentMethodRepo = FakeOtherPaymentMethodRepo()
    private val checkouts = mutableListOf<Checkout>()
    private lateinit var viewModel: MainScreenViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        mockkStatic(Affirm::class)
        every { Affirm.initialize(any()) } just runs
        every { Affirm.startCheckout(any<Activity>(), any<Checkout>(), any<Boolean>()) } answers {
            checkouts += secondArg<Checkout>()
        }
        every { Affirm.handleCheckoutData(any(), any(), any(), any()) } returns false
    }

    @After
    fun tearDown() {
        unmockkStatic(Affirm::class)
        Dispatchers.resetMain()
    }

    @Test
    fun `without a surcharge the button opens Affirm directly`() {
        showMainScreen(surcharge = null)

        clickAffirm()

        composeTestRule.waitUntil(5_000) { checkouts.size == 1 }
        assertEquals(49_900, checkouts.single().total())
        composeTestRule.onNodeWithText("Affirm fee").assertDoesNotExist()
    }

    @Test
    fun `with a surcharge the sheet is shown before Affirm opens`() {
        showMainScreen(surcharge = 10.0)

        clickAffirm()

        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithText("Affirm fee").fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(0, checkouts.size)

        composeTestRule.onNodeWithText("Proceed to Pay").performClick()

        composeTestRule.waitUntil(5_000) { checkouts.size == 1 }
        assertEquals(50_900, checkouts.single().total())
    }

    @Test
    fun `cancel removes the surcharge from the amount and stops the loader`() {
        startWithSurcharge()

        deliverVcn { onAffirmVcnCheckoutCancelled() }

        composeTestRule.waitUntil(5_000) { CheckoutDetailsHandler.amountFlow.value == 499.0 }
        assertEquals(false, viewModel.isBoxPayAnimationLoading.value)
        assertNull(otherPaymentMethodRepo.lastToken)
    }

    @Test
    fun `failure removes the surcharge from the amount and stops the loader`() {
        startWithSurcharge()

        deliverVcn { onAffirmVcnCheckoutError("declined") }

        composeTestRule.waitUntil(5_000) { CheckoutDetailsHandler.amountFlow.value == 499.0 }
        assertEquals(false, viewModel.isBoxPayAnimationLoading.value)
        assertNull(otherPaymentMethodRepo.lastToken)
    }

    @Test
    fun `success sends the token as bnpl affirm with the surcharge code`() {
        startWithSurcharge()
        val card = mockk<CardDetails> { every { checkoutToken() } returns "tok_vcn" }

        deliverVcn { onAffirmVcnCheckoutSuccess(card) }

        composeTestRule.waitUntil(5_000) { otherPaymentMethodRepo.lastToken != null }
        assertEquals("tok_vcn", otherPaymentMethodRepo.lastToken)
        assertEquals("bnpl/affirm", otherPaymentMethodRepo.lastInstrumentDetails)
        assertEquals("buynowpaylater", otherPaymentMethodRepo.lastPaymentType)
        assertEquals(listOf("affirm_fee"), otherPaymentMethodRepo.lastSurcharges)
        assertEquals(509.0, CheckoutDetailsHandler.amountFlow.value)
    }

    private fun startWithSurcharge() {
        showMainScreen(surcharge = 10.0)
        clickAffirm()
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithText("Proceed to Pay").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("Proceed to Pay").performClick()
        composeTestRule.waitUntil(5_000) { checkouts.size == 1 }
    }

    private fun clickAffirm() {
        composeTestRule.waitUntil(5_000) {
            composeTestRule.onAllNodesWithContentDescription("affirm pay ")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithContentDescription("affirm pay ").performClick()
    }

    private fun deliverVcn(event: Affirm.VcnCheckoutCallbacks.() -> Unit) {
        every { Affirm.handleVcnCheckoutData(any(), any(), any(), any()) } answers {
            firstArg<Affirm.VcnCheckoutCallbacks>().event()
            true
        }
        composeTestRule.runOnUiThread {
            AffirmSDK.handleActivityResult(composeTestRule.activity, 8002, Activity.RESULT_OK, null)
        }
    }

    private fun showMainScreen(surcharge: Double?) {
        AffirmSDK.register(composeTestRule.activity)
        CheckoutDetailsHandler.setCheckoutToken(
            shopperToken = null,
            token = "test_token",
            isTestEnv = true,
            isSuccessScreenVisible = true,
            ctaBorderRadius = 8,
            isSICheckboxChecked = false,
            isSICheckboxEnabled = false,
            isFailedScreenVisible = true,
            showQROnLoad = false,
            focusedTextInputBorderColor = "#CCCCCC",
            unfocusedTextInputBorderColor = "#DDDDDD",
        )
        mainScreenRepo.sessionDetailsResult = ApiResponse.Success(sessionDetails(), responseCode = 200)
        mainScreenRepo.surchargeResult = if (surcharge == null) {
            ApiResponse.Error(message = "no surcharge")
        } else {
            ApiResponse.Success(surchargeResponse(surcharge), responseCode = 200)
        }
        viewModel = MainScreenViewModel(
            repo = mainScreenRepo,
            analyticsRepo = FakeCallUIAnalyticsRepo(),
            otherPaymentMethodRepo = otherPaymentMethodRepo,
            instantOfferRepo = FakeInstantOfferRepo(),
            fetchStatusRepo = FakeFetchStatusRepo(),
            cardScreenRepo = FakeCardScreenRepo(),
        )

        composeTestRule.setContent {
            initializeKamelApplicationContext(ApplicationProvider.getApplicationContext())
            CompositionLocalProvider(LocalInspectionMode provides true) {
                PreviewContextConfigurationEffect()
            }
            ProvideSDKFonts(currentLanguage = CheckoutDetailsHandler.checkoutDetails.localeCode) {
                MainScreen(
                    viewModel = viewModel, onProceedCardScreen = {}, onProceedEMIScreen = {},
                    onProceedAddressScreen = {}, onProceedSavedAddressScreen = {}, onProceedNetBankingScreen = {},
                    onProceedWalletScreen = {}, onProceedBNPLScreen = {}, onProceedUPITimerScreen = {},
                    onShowSwipeToPay = {}, onProceedInstantOfferScreen = {}, selectedOfferCode = "",
                    onSetSelectedOfferCode = {}, onProceedPayNowScreen = {},
                )
            }
        }
    }

    private fun surchargeResponse(fee: Double) = FetchSurchargeResponse(
        amountBeforeSurcharge = null,
        appliedCharges = listOf(
            FetchSurchargeResponse.AppliedSurcharge(
                surchargeDetails = FetchSurchargeResponse.SurchargeDetails(
                    title = "Affirm fee",
                    surchargeCode = "affirm_fee",
                    applicableOn = "buynowpaylater",
                    network = "Affirm",
                ),
                calculatedSurchargeFee = fee,
            )
        ),
        finalAmountAfterMarriage = null,
    )

    private fun sessionDetails() = SessionDetails(
        configs = Configs(
            paymentMethods = listOf(
                PaymentMethod(id = "card_1", type = "Card", brand = "Card"),
                Json.decodeFromString(
                    PaymentMethod.serializer(),
                    """{"id":"affirm_1","type":"BuyNowPayLater","brand":"Affirm","additionalData":{"publicApiKey":"pk_test"}}"""
                ),
            ),
            enabledFields = emptyList(),
        ),
        paymentDetails = PaymentDetails(
            context = PaymentContext(countryCode = "US", localeCode = "en-US"),
            money = Money(currencySymbol = "$", currencyCode = "USD", amount = 499.0),
            shopper = Shopper(
                firstName = "Jane", lastName = "Doe", email = "jane@example.com",
                uniqueReference = "shopper_1",
                deliveryAddress = DeliveryAddress(
                    address1 = "1 Main St", city = "San Francisco", state = "CA",
                    countryCode = "US", postalCode = "94105",
                ),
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
}
