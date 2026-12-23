package com.crossplatform.sdk.presentation.viewmodel

import kotlinx.coroutines.CompletableDeferred
import app.cash.turbine.test
import com.crossplatform.sdk.data.ApiResponse
import com.crossplatform.sdk.data.model.Method
import com.crossplatform.sdk.data.model.PaymentActions
import com.crossplatform.sdk.data.model.PaymentMethod
import com.crossplatform.sdk.data.model.PaymentMethodPostResponse
import com.crossplatform.sdk.data.model.TransactionStatus
import com.crossplatform.sdk.fakes.FakeCallUIAnalyticsRepo
import com.crossplatform.sdk.fakes.FakeCardScreenRepo
import com.crossplatform.sdk.fakes.FakeFetchStatusRepo
import com.crossplatform.sdk.fakes.FakeMainScreenRepo
import com.crossplatform.sdk.fakes.FakeOtherPaymentMethodRepo
import com.crossplatform.sdk.presentation.UiState
import com.crossplatform.sdk.data.handler.CheckoutDetailsHandler
import com.crossplatform.sdk.data.handler.SDKPaymentResponseHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class BoxPayElementsViewModelTest {

    private lateinit var mainScreenRepo: FakeMainScreenRepo
    private lateinit var cardRepo: FakeCardScreenRepo
    private lateinit var analyticsRepo: FakeCallUIAnalyticsRepo
    private lateinit var fetchStatusRepo: FakeFetchStatusRepo
    private lateinit var otherPaymentMethodRepo: FakeOtherPaymentMethodRepo
    private lateinit var viewModel: BoxPayElementsViewModel

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        mainScreenRepo = FakeMainScreenRepo()
        cardRepo = FakeCardScreenRepo()
        analyticsRepo = FakeCallUIAnalyticsRepo()
        fetchStatusRepo = FakeFetchStatusRepo()
        otherPaymentMethodRepo = FakeOtherPaymentMethodRepo()
        // init{} calls loadSession(), which short-circuits safely on the
        // default empty token (same guard as MainScreenViewModel).
        viewModel = BoxPayElementsViewModel(mainScreenRepo, cardRepo, analyticsRepo, fetchStatusRepo, otherPaymentMethodRepo)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // ── Card validation (identical logic to CardScreenViewModel) ────────────

    @Test
    fun `isValidCardNumberByLuhn accepts a known-valid card number`() {
        assertTrue(viewModel.isValidCardNumberByLuhn("4532015112830366"))
    }

    @Test
    fun `formatExpiryForApi converts MMYY into YYYY-MM`() {
        assertEquals("2030-05", viewModel.formatExpiryForApi("0530"))
    }

    @Test
    fun `handleCardNumberChange strips non-digits and caps at 19 digits`() {
        viewModel.handleCardNumberChange("4111 1111-1111 11119999", isTestEnv = false)

        assertEquals("4111111111111111999", viewModel.cardNumberText.value)
    }

    @Test
    fun `checkCardValid is true only once every field is valid`() {
        viewModel.cardNumberText.value = "4111111111111111"
        viewModel.cardExpiryText.value = "1230"
        viewModel.cardCvvText.value = "123"
        viewModel.cardHolderNameText.value = "Jane Doe"

        viewModel.checkCardValid(isTestEnv = false)

        assertTrue(viewModel.cardValid.value)
    }

    // ── postCardRequest ───────────────────────────────────────────────────

    @Test
    fun `postCardRequest with an html action opens the webview`() = runTest {
        cardRepo.postCardDetailsResult = ApiResponse.Success(
            PaymentMethodPostResponse(
                transactionId = "txn_1", transactionTimestampLocale = "12 Aug 2026",
                status = TransactionStatus(status = "RequiresAction", reason = "", reasonCode = ""),
                actions = listOf(PaymentActions(type = "html", htmlPageString = "<html>3DS</html>")),
                paymentMethod = Method(type = "Card", brand = "VISA"),
            ),
            responseCode = 200,
        )

        viewModel.postCardRequest(isSICheckBoxClicked = false, surcharge = null)

        assertEquals("<html>3DS</html>", viewModel.setWebViewHtml.value)
        assertTrue(viewModel.showWebViewScreen.value)
    }

    @Test
    fun `postCardRequest turns off the loading animation on error`() = runTest {
        cardRepo.postCardDetailsResult = ApiResponse.Error(message = "declined")

        viewModel.postCardRequest(isSICheckBoxClicked = false, surcharge = null)

        assertEquals(false, viewModel.isBoxPayAnimationLoading.value)
    }

    // ── loadBanksList / onSearch ──────────────────────────────────────────

    @Test
    fun `loadBanksList maps and sorts the requested payment method type`() = runTest {
        otherPaymentMethodRepo.getPaymentMethodsResult = ApiResponse.Success(
            listOf(
                PaymentMethod(id = "sbi", type = "NetBanking", brand = "NetBanking", title = "SBI"),
                PaymentMethod(id = "hdfc", type = "NetBanking", brand = "NetBanking", title = "HDFC"),
            ),
            responseCode = 200,
        )

        viewModel.loadBanksList(type = "netbanking")

        assertIs<UiState.Success<*>>(viewModel.uiState.value)
        val names = (viewModel.uiState.value as UiState.Success<List<*>>).data
            .map { (it as com.crossplatform.sdk.domain.model.SelectedPaymentMethod).displayName }
        assertEquals(listOf("HDFC", "SBI"), names)
    }

    @Test
    fun `onSearch filters the loaded list client-side`() = runTest {
        otherPaymentMethodRepo.getPaymentMethodsResult = ApiResponse.Success(
            listOf(
                PaymentMethod(id = "sbi", type = "NetBanking", brand = "NetBanking", title = "SBI"),
                PaymentMethod(id = "hdfc", type = "NetBanking", brand = "NetBanking", title = "HDFC"),
            ),
            responseCode = 200,
        )
        viewModel.loadBanksList(type = "netbanking")

        viewModel.onSearch("hd")

        val names = (viewModel.uiState.value as UiState.Success<List<*>>).data
            .map { (it as com.crossplatform.sdk.domain.model.SelectedPaymentMethod).displayName }
        assertEquals(listOf("HDFC"), names)
        assertEquals("hd", viewModel.netBankingSearchQuery.value)
    }

    // ── PaySelection -> isPayable (unique to the Elements embedded mode) ───

    @Test
    fun `isPayable starts false with no selection`() = runTest {
        viewModel.isPayable.test {
            assertFalse(awaitItem())
        }
    }

    @Test
    fun `an Instrument selection is payable as soon as its value is non-blank`() = runTest {
        viewModel.isPayable.test {
            assertFalse(awaitItem()) // initial

            viewModel.setPaySelection(BoxPayElementsViewModel.PaySelection.Instrument(value = "HDFC", type = "netbanking"))
            assertTrue(awaitItem())
        }
    }

    @Test
    fun `a SavedCard selection is payable only when its instrumentRef is non-blank`() = runTest {
        viewModel.isPayable.test {
            assertFalse(awaitItem()) // initial

            viewModel.setPaySelection(BoxPayElementsViewModel.PaySelection.SavedCard(instrumentRef = ""))
            // blank instrumentRef -> no new distinct emission expected here since
            // both None and this evaluate to `false`; assert current state directly instead.
            assertEquals(false, viewModel.isPayable.value)

            viewModel.setPaySelection(BoxPayElementsViewModel.PaySelection.SavedCard(instrumentRef = "ref_1"))
            assertTrue(awaitItem())
        }
    }

    // ── nativeOtpPageExpired -> /expire ────────────────────────────────────

    private fun expireResponse(status: String) = ApiResponse.Success(
        PaymentMethodPostResponse(
            transactionId = "txn_expire",
            transactionTimestampLocale = "12 Aug 2026",
            status = TransactionStatus(status = status, reason = "", reasonCode = ""),
            paymentMethod = Method(type = "Card", brand = "VISA"),
        ),
        responseCode = 200,
    )

    private fun startPendingOtpTransaction() {
        CheckoutDetailsHandler.resetToDefault()
        CheckoutDetailsHandler.setStatusAndTransID(status = "REQUIRESACTION", transactionId = "txn_expire")
    }

    private fun assertOnlyExpiredSheetShown() {
        assertTrue(viewModel.showExpiredNativeOtpBottomSheet.value)
        assertEquals("REQUIRESACTION", CheckoutDetailsHandler.transactionFlow.value.first)
        assertFalse(CheckoutDetailsHandler.isSessionExpiredFlow.value)
        assertFalse(CheckoutDetailsHandler.isPaymentFailedFlow.value)
        assertFalse(viewModel.isBoxPayAnimationLoading.value)
    }

    @Test
    fun `expired native otp sheet is hidden until the otp timer expires`() {
        assertFalse(viewModel.showExpiredNativeOtpBottomSheet.value)
    }

    @Test
    fun `nativeOtpPageExpired calls expire and shows the expired sheet`() = runTest {
        startPendingOtpTransaction()
        cardRepo.expireTransactionResult = expireResponse("Expired")

        viewModel.nativeOtpPageExpired()

        assertEquals(1, cardRepo.expireCallCount)
        assertEquals("txn_expire", cardRepo.lastExpireTransactionId)
        assertOnlyExpiredSheetShown()
    }

    @Test
    fun `nativeOtpPageExpired shows the expired sheet when the call errors`() = runTest {
        startPendingOtpTransaction()
        cardRepo.expireTransactionResult = ApiResponse.Error(message = "network down")

        viewModel.nativeOtpPageExpired()

        assertEquals(1, cardRepo.expireCallCount)
        assertOnlyExpiredSheetShown()
    }

    // Documents the "response is ignored" design. Keep only if the backend confirms it is safe.
    @Test
    fun `nativeOtpPageExpired ignores the status in the expire response`() = runTest {
        listOf("Success", "Processing", "Failed").forEach { status ->
            startPendingOtpTransaction()
            viewModel.showExpiredNativeOtpBottomSheet.value = false
            cardRepo.expireTransactionResult = expireResponse(status)

            viewModel.nativeOtpPageExpired()

            assertOnlyExpiredSheetShown()
        }
    }

    @Test
    fun `expired sheet shows while the expire call is still pending`() = runTest {
        startPendingOtpTransaction()
        val gate = CompletableDeferred<Unit>()
        cardRepo.expireGate = gate
        cardRepo.expireTransactionResult = expireResponse("Expired")

        viewModel.nativeOtpPageExpired()

        assertFalse(gate.isCompleted)
        assertEquals(1, cardRepo.expireCallCount)
        assertTrue(viewModel.showExpiredNativeOtpBottomSheet.value)

        gate.complete(Unit)
        assertOnlyExpiredSheetShown()
    }

    @Test
    fun `expired sheet can be shown again after it is dismissed`() = runTest {
        startPendingOtpTransaction()
        cardRepo.expireTransactionResult = expireResponse("Expired")
        viewModel.nativeOtpPageExpired()
        viewModel.showExpiredNativeOtpBottomSheet.value = false

        viewModel.nativeOtpPageExpired()

        assertTrue(viewModel.showExpiredNativeOtpBottomSheet.value)
        assertEquals(2, cardRepo.expireCallCount)
    }

    // Matches the current code. If the merchant app SHOULD get a result, assert that instead.
    @Test
    fun `nativeOtpPageExpired does not deliver a result to the merchant`() = runTest {
        startPendingOtpTransaction()
        cardRepo.expireTransactionResult = expireResponse("Expired")
        var delivered = 0
        SDKPaymentResponseHandler.set { delivered++ }
        try {
            viewModel.nativeOtpPageExpired()

            assertEquals(0, delivered)
        } finally {
            SDKPaymentResponseHandler.set {}
        }
    }

    @Test
    fun `submitOtp stops the loader when the submit call itself fails`() = runTest {
        cardRepo.submitOtpResult = ApiResponse.Error(message = "network down")

        viewModel.submitOtp("123456", false)

        assertFalse(viewModel.isNativeOtpLoading.value)
    }

    // ── postEditSavedCard ────────────────────────────────────────────────────

    private fun savedCard(id: String, name: String) = com.crossplatform.sdk.domain.model.SelectedPaymentMethod(
        type = "Card", id = id, displayName = name, displayValue = "•••• 1111",
        imageUrl = "", instrumentType = id, isLastUsed = null, isSelected = null,
    )

    private fun editedInstrument(nickName: String?) = com.crossplatform.sdk.data.model.RecommendedInstrumentsResponse(
        type = "Card", brand = "VISA", instrumentRef = "card_1",
        displayValue = "•••• 1111", logoUrl = null, cardNickName = nickName,
    )

    private fun seedCards() {
        val cards = listOf(savedCard("card_1", "Old name"), savedCard("card_2", "Other card"))
        viewModel.cardsRecommendedList.value = cards
        viewModel.recommendedList.value = cards
    }

    @Test
    fun `postEditSavedCard success renames the card in both lists`() = runTest {
        seedCards()
        mainScreenRepo.editSavedCardResult = ApiResponse.Success(editedInstrument("New name"), responseCode = 200)

        viewModel.postEditSavedCard("card_1", "New name")

        assertEquals(listOf("New name", "Other card"), viewModel.cardsRecommendedList.value.map { it.displayName })
        assertEquals(listOf("New name", "Other card"), viewModel.recommendedList.value.map { it.displayName })
    }

    @Test
    fun `postEditSavedCard sends the new nickname and instrument ref to the repo`() = runTest {
        seedCards()
        mainScreenRepo.editSavedCardResult = ApiResponse.Success(editedInstrument("New name"), responseCode = 200)

        viewModel.postEditSavedCard("card_1", "New name")

        assertEquals("New name", mainScreenRepo.lastEditedNickName)
        assertEquals("card_1", mainScreenRepo.lastEditedInstrumentRef)
    }

    @Test
    fun `postEditSavedCard uses the nickname returned by the server`() = runTest {
        seedCards()
        mainScreenRepo.editSavedCardResult = ApiResponse.Success(editedInstrument("Normalised"), responseCode = 200)

        viewModel.postEditSavedCard("card_1", "  Normalised  ")

        assertEquals("Normalised", viewModel.cardsRecommendedList.value.first().displayName)
    }

    @Test
    fun `postEditSavedCard falls back to the typed nickname when the server returns none`() = runTest {
        seedCards()
        mainScreenRepo.editSavedCardResult = ApiResponse.Success(editedInstrument(null), responseCode = 200)

        viewModel.postEditSavedCard("card_1", "Typed name")

        assertEquals("Typed name", viewModel.cardsRecommendedList.value.first().displayName)
    }

    @Test
    fun `postEditSavedCard reports success to the caller and stops the loader`() = runTest {
        seedCards()
        mainScreenRepo.editSavedCardResult = ApiResponse.Success(editedInstrument("New name"), responseCode = 200)
        var result: Boolean? = null

        viewModel.postEditSavedCard("card_1", "New name") { result = it }

        assertEquals(true, result)
        assertEquals(false, viewModel.isBoxPayAnimationLoading.value)
    }

    @Test
    fun `postEditSavedCard error leaves both lists unchanged and stops the loader`() = runTest {
        seedCards()
        mainScreenRepo.editSavedCardResult = ApiResponse.Error(message = "rejected")
        var result: Boolean? = null

        viewModel.postEditSavedCard("card_1", "New name") { result = it }

        assertEquals(false, result)
        assertEquals(listOf("Old name", "Other card"), viewModel.cardsRecommendedList.value.map { it.displayName })
        assertEquals(listOf("Old name", "Other card"), viewModel.recommendedList.value.map { it.displayName })
        assertEquals(false, viewModel.isBoxPayAnimationLoading.value)
    }

    // ── loadBanksList: Loading is always cleared ──────────────────────────

    private val oneWallet = listOf(PaymentMethod(id = "w1", type = "Wallet", brand = "Wallet", title = "Wallet One"))

    @Test
    fun `loadBanksList clears Loading on success`() = runTest {
        val gate = CompletableDeferred<Unit>()
        otherPaymentMethodRepo.getPaymentMethodsResult = ApiResponse.Success(oneWallet, responseCode = 200)
        otherPaymentMethodRepo.beforePaymentMethodsReturns = { gate.await() }

        viewModel.loadBanksList("Wallet")
        assertIs<UiState.Loading>(viewModel.uiState.value)
        gate.complete(Unit)

        assertIs<UiState.Success<*>>(viewModel.uiState.value)
    }

    @Test
    fun `loadBanksList clears Loading on failure`() = runTest {
        otherPaymentMethodRepo.getPaymentMethodsResult = ApiResponse.Error(message = "boom")

        viewModel.loadBanksList("Wallet")

        assertIs<UiState.Error>(viewModel.uiState.value)
    }

    @Test
    fun `a replaced loadBanksList request does not leave Loading or overwrite the newer result`() = runTest {
        val gate = CompletableDeferred<Unit>()
        otherPaymentMethodRepo.getPaymentMethodsResult = ApiResponse.Error(message = "stale")
        otherPaymentMethodRepo.beforePaymentMethodsReturns = { gate.await() }
        viewModel.loadBanksList("NetBanking")

        otherPaymentMethodRepo.beforePaymentMethodsReturns = null
        otherPaymentMethodRepo.getPaymentMethodsResult = ApiResponse.Success(oneWallet, responseCode = 200)
        viewModel.loadBanksList("Wallet")
        gate.complete(Unit)

        assertIs<UiState.Success<*>>(viewModel.uiState.value)
    }

    // ── web view state ────────────────────────────────────────────────────

    @Test
    fun `the url and html written by card flows are what the web view reads`() {
        viewModel.url.value = "https://bank.example.com/3ds"
        viewModel.htmlString.value = "<html>3DS</html>"

        assertEquals("https://bank.example.com/3ds", viewModel.setWebViewUrl.value)
        assertEquals("<html>3DS</html>", viewModel.setWebViewHtml.value)
    }

    @Test
    fun `opening the web view keeps the page and dismissing it clears the page`() {
        viewModel.url.value = "https://bank.example.com/3ds"
        viewModel.setWebViewScreen(true)
        assertEquals("https://bank.example.com/3ds", viewModel.setWebViewUrl.value)

        viewModel.onWebViewDismissed()

        assertFalse(viewModel.showWebViewScreen.value)
        assertEquals("", viewModel.setWebViewUrl.value)
        assertEquals("", viewModel.setWebViewHtml.value)
    }
}
