package com.crossplatform.sdk.presentation.viewmodel

import com.crossplatform.sdk.data.ApiResponse
import com.crossplatform.sdk.data.handler.CheckoutDetailsHandler
import com.crossplatform.sdk.data.model.AppliedOfferResponse
import com.crossplatform.sdk.data.model.PaymentMethod
import com.crossplatform.sdk.data.model.RemainingAttempt
import com.crossplatform.sdk.domain.model.FailureOutcome
import com.crossplatform.sdk.domain.model.SelectedPaymentMethod
import com.crossplatform.sdk.domain.model.SurchargeModel
import com.crossplatform.sdk.domain.model.TransactionStatusEnum
import com.crossplatform.sdk.fakes.FakeCallUIAnalyticsRepo
import com.crossplatform.sdk.fakes.FakeCardScreenRepo
import com.crossplatform.sdk.fakes.FakeFetchStatusRepo
import com.crossplatform.sdk.fakes.FakeInstantOfferRepo
import com.crossplatform.sdk.fakes.FakeMainScreenRepo
import com.crossplatform.sdk.fakes.FakeOtherPaymentMethodRepo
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
import kotlin.test.assertTrue

/**
 * Covers [MainScreenViewModel] methods that aren't already exercised
 * end-to-end through [MainScreenScreenTest] (which drives `loadSession()`
 * via the real screen). This file targets the standalone methods directly:
 * offer application/removal and base64 decoding.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MainScreenViewModelTest {

    private lateinit var mainScreenRepo: FakeMainScreenRepo
    private lateinit var otherPaymentMethodRepo: FakeOtherPaymentMethodRepo
    private lateinit var instantOfferRepo: FakeInstantOfferRepo
    private lateinit var analyticsRepo: FakeCallUIAnalyticsRepo
    private lateinit var fetchStatusRepo: FakeFetchStatusRepo
    private lateinit var viewModel: MainScreenViewModel

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        mainScreenRepo = FakeMainScreenRepo()
        otherPaymentMethodRepo = FakeOtherPaymentMethodRepo()
        instantOfferRepo = FakeInstantOfferRepo()
        analyticsRepo = FakeCallUIAnalyticsRepo()
        fetchStatusRepo = FakeFetchStatusRepo()
        // loadSession() would fire in init{} and fail fast (empty token) —
        // harmless here since these tests call other methods directly.
        viewModel = MainScreenViewModel(mainScreenRepo, analyticsRepo, otherPaymentMethodRepo, instantOfferRepo, fetchStatusRepo, FakeCardScreenRepo())
    }

    @AfterTest
    fun tearDown() {
        CheckoutDetailsHandler.setSurchargeDetails(emptyList())
        Dispatchers.resetMain()
    }

    // ── Apple Pay ────────────────────────────────────────────────────────────

    @Test
    fun `onProceedApplePay initiates a direct Apple Pay wallet payment`() = runTest {
        viewModel.onProceedApplePay("apple_token", listOf("wallet_fee"))

        assertEquals("wallet/applepay-direct", otherPaymentMethodRepo.lastInstrumentDetails)
        assertEquals("wallet", otherPaymentMethodRepo.lastPaymentType)
        assertEquals("apple_token", otherPaymentMethodRepo.lastToken)
        assertEquals(listOf("wallet_fee"), otherPaymentMethodRepo.lastSurcharges)
    }

    // ── postSavedCardRequest: swipeToPay flag ────────────────────────────────

    @Test
    fun `postSavedCardRequest passes isPaidUsingSwipeToPay = true through to the repo`() = runTest {
        mainScreenRepo.savedCardPostResult = ApiResponse.Error(message = "stop here")

        viewModel.postSavedCardRequest("ref_1", isSICheckboxChecked = false, isPaidUsingSwipeToPay = true)

        assertEquals(true, mainScreenRepo.lastSavedCardSwipeToPay)
    }

    @Test
    fun `postSavedCardRequest defaults isPaidUsingSwipeToPay to false`() = runTest {
        mainScreenRepo.savedCardPostResult = ApiResponse.Error(message = "stop here")

        viewModel.postSavedCardRequest("ref_1", isSICheckboxChecked = false)

        assertEquals(false, mainScreenRepo.lastSavedCardSwipeToPay)
    }

    // ── saved card / recommended / Swipe to Pay: surcharge codes ────────────

    private fun cardSurcharge(code: String, network: String = "", classification: String = "") =
        SurchargeModel(
            applicableOn = "card", title = code, surchargeCode = code, network = network,
            classification = classification, amount = 5.0, description = ""
        )

    private fun card(ref: String, brand: String) = SelectedPaymentMethod(
        type = "card", id = ref, displayName = ref, displayValue = ref, imageUrl = "",
        instrumentType = ref, isLastUsed = false, isSelected = false, brand = brand
    )

    private fun givenCardSurcharges() {
        CheckoutDetailsHandler.setSurchargeDetails(
            listOf(
                cardSurcharge("all_cards"),
                cardSurcharge("visa_only", network = "VISA"),
                cardSurcharge("master_only", network = "MasterCard"),
                cardSurcharge("credit_only", classification = "Credit"),
            )
        )
        mainScreenRepo.savedCardPostResult = ApiResponse.Error(message = "stop here")
    }

    @Test
    fun `saved card request sends the surcharge codes of that card`() = runTest {
        givenCardSurcharges()
        viewModel.cardsRecommendedList.value = listOf(card("ref_visa", "VISA"))

        viewModel.postSavedCardRequest("ref_visa", isSICheckboxChecked = false)

        assertEquals(listOf("all_cards", "visa_only"), mainScreenRepo.lastSavedCardSurcharges)
    }

    @Test
    fun `recommended card request sends the surcharge codes of that card`() = runTest {
        givenCardSurcharges()
        viewModel.recommendedList.value = listOf(card("ref_master", "Master Card"))

        viewModel.postSavedCardRequest("ref_master", isSICheckboxChecked = false)

        assertEquals(listOf("all_cards", "master_only"), mainScreenRepo.lastSavedCardSurcharges)
    }

    @Test
    fun `swipe to pay card request sends the surcharge codes of that card`() = runTest {
        givenCardSurcharges()
        viewModel.recommendedList.value = listOf(card("ref_visa", "VISA"))

        viewModel.postSavedCardRequest("ref_visa", isSICheckboxChecked = false, isPaidUsingSwipeToPay = true)

        assertEquals(listOf("all_cards", "visa_only"), mainScreenRepo.lastSavedCardSurcharges)
    }

    @Test
    fun `saved card request sends no surcharges when none apply`() = runTest {
        CheckoutDetailsHandler.setSurchargeDetails(emptyList())
        mainScreenRepo.savedCardPostResult = ApiResponse.Error(message = "stop here")

        viewModel.postSavedCardRequest("ref_1", isSICheckboxChecked = false)

        assertEquals(null, mainScreenRepo.lastSavedCardSurcharges)
    }

    // ── decodeBase64Url ──────────────────────────────────────────────────────

    @Test
    fun `decodeBase64Url decodes a standard base64 string`() {
        // "hello world" base64-encoded
        val result = viewModel.decodeBase64Url("aGVsbG8gd29ybGQ=")

        assertEquals("hello world", result)
    }

    @Test
    fun `decodeBase64Url on invalid input marks the session failed and returns the error text`() {
        val before = CheckoutDetailsHandler.checkoutDetails.isPaymentFailed

        val result = viewModel.decodeBase64Url("not-valid-base64!!!")

        assertTrue(result.isNotBlank())
        assertEquals(!before, CheckoutDetailsHandler.checkoutDetails.isPaymentFailed) // setSessionFailed() toggles it
    }

    // ── applyOffer / removeOffer ────────────────────────────────────────────

    @Test
    fun `applyOffer updates the amount by the applied discount and refetches payment methods`() = runTest {
        instantOfferRepo.applyOfferResult = ApiResponse.Success(
            AppliedOfferResponse(
                originalAmount = 1000.0,
                evaluatedOffers = listOf(AppliedOfferResponse.EvaluatedOffers(title = "Save10", description = null, appliedDiscountAmount = 100.0)),
                finalAmount = 900.0,
            ),
            responseCode = 200,
        )
        otherPaymentMethodRepo.getPaymentMethodsResult = ApiResponse.Success(listOf(PaymentMethod(id = "pm_1", type = "Card", brand = "Card")), responseCode = 200)
        mainScreenRepo.surchargeResult = ApiResponse.Error(message = "no surcharge")

        viewModel.applyOffer(selectedCode = "SAVE10", amount = 1000.0)

        assertEquals(900.0, CheckoutDetailsHandler.checkoutDetails.amount)
        assertEquals("SAVE10", CheckoutDetailsHandler.checkoutDetails.appliedOfferId)
        assertEquals(false, viewModel.isBoxPayAnimationLoading.value)
        assertEquals(900.0, otherPaymentMethodRepo.lastGetPaymentMethodsAmount)
    }

    @Test
    fun `applyOffer with no evaluated offers treats the discount as zero`() = runTest {
        instantOfferRepo.applyOfferResult = ApiResponse.Success(
            AppliedOfferResponse(originalAmount = 1000.0, evaluatedOffers = emptyList(), finalAmount = 1000.0),
            responseCode = 200,
        )
        otherPaymentMethodRepo.getPaymentMethodsResult = ApiResponse.Success(emptyList(), responseCode = 200)
        mainScreenRepo.surchargeResult = ApiResponse.Error(message = "no surcharge")

        viewModel.applyOffer(selectedCode = "SAVE10", amount = 1000.0)

        assertEquals(1000.0, CheckoutDetailsHandler.checkoutDetails.amount) // unchanged, discount was 0
    }

    @Test
    fun `applyOffer turns off the loading animation on error without changing the amount`() = runTest {
        val amountBefore = CheckoutDetailsHandler.checkoutDetails.amount
        instantOfferRepo.applyOfferResult = ApiResponse.Error(message = "offer invalid")

        viewModel.applyOffer(selectedCode = "BAD_CODE", amount = 1000.0)

        assertEquals(false, viewModel.isBoxPayAnimationLoading.value)
        assertEquals(amountBefore, CheckoutDetailsHandler.checkoutDetails.amount)
    }

    @Test
    fun `removeOffer restores the original amount by adding back the discount and clears the applied offer`() = runTest {
        otherPaymentMethodRepo.getPaymentMethodsResult = ApiResponse.Success(emptyList(), responseCode = 200)
        mainScreenRepo.surchargeResult = ApiResponse.Error(message = "no surcharge")

        viewModel.removeOffer(discountAmount = 100.0, amount = 900.0)

        assertEquals(1000.0, CheckoutDetailsHandler.checkoutDetails.amount) // 900 + 100
        assertEquals("", CheckoutDetailsHandler.checkoutDetails.appliedOfferId)
        assertEquals(false, viewModel.isBoxPayAnimationLoading.value)
    }

    // ── callCheckoutSessionExpireModal / callCheckoutSessionSuccessModal ─────

    @Test
    fun `callCheckoutSessionExpireModal records EXPIRED status and flips the expired flag once`() {
        val before = CheckoutDetailsHandler.checkoutDetails.isSessionExpired

        viewModel.callCheckoutSessionExpireModal(transactionId = "txn_exp")

        val details = CheckoutDetailsHandler.checkoutDetails
        assertEquals("EXPIRED", details.status)
        assertEquals("txn_exp", details.transactionId)
        assertEquals(!before, details.isSessionExpired)
    }

    @Test
    fun `callCheckoutSessionSuccessModal records SUCCESS status method and time and flips the success flag once`() {
        val before = CheckoutDetailsHandler.checkoutDetails.isPaymentSuccessful

        viewModel.callCheckoutSessionSuccessModal(
            transactionId = "txn_ok",
            dateNTime = "18/11/2026 17:10",
            paymentMethod = "VISA"
        )

        val details = CheckoutDetailsHandler.checkoutDetails
        assertEquals("SUCCESS", details.status)
        assertEquals("txn_ok", details.transactionId)
        assertEquals(!before, details.isPaymentSuccessful)
    }

    @Test
    fun `callCheckoutSessionSuccessModal records PROCESSING status and still shows the success page`() {
        val before = CheckoutDetailsHandler.checkoutDetails.isPaymentSuccessful

        viewModel.callCheckoutSessionSuccessModal(
            transactionId = "txn_proc",
            dateNTime = "18/11/2026 17:10",
            paymentMethod = "VISA",
            status = TransactionStatusEnum.PROCESSING
        )

        val details = CheckoutDetailsHandler.checkoutDetails
        assertEquals("PROCESSING", details.status)
        assertEquals("txn_proc", details.transactionId)
        assertEquals(!before, details.isPaymentSuccessful)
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

    @Test
    fun `deleting a saved card removes it from the recommended list too`() = runTest {
        seedCards()
        mainScreenRepo.deleteSavedCardResult = ApiResponse.Success(emptyList(), responseCode = 200)

        viewModel.onClickDeleteSavedCard("card_1")

        assertEquals(listOf("card_2"), viewModel.cardsRecommendedList.value.map { it.id })
        assertEquals(listOf("card_2"), viewModel.recommendedList.value.map { it.id })
    }

    @Test
    fun `a failed delete keeps the card in the recommended list`() = runTest {
        seedCards()
        mainScreenRepo.deleteSavedCardResult = ApiResponse.Error(message = "failed")

        viewModel.onClickDeleteSavedCard("card_1")

        assertEquals(listOf("card_1", "card_2"), viewModel.recommendedList.value.map { it.id })
    }

    // ── resolveFailureOutcome (fetches fresh data on each failure) ──────────

    private fun stub(vararg a: Triple<String, Int, Boolean>) {
        mainScreenRepo.remainingAttemptsResult =
            ApiResponse.Success(a.map { RemainingAttempt(it.first, it.second, it.third) }, responseCode = 200)
    }

    @Test
    fun `resolveFailureOutcome shows the error while attempts remain`() = runTest {
        stub(Triple("Upi", 2, false), Triple("Wallet", 2, false))

        assertEquals(FailureOutcome.ShowError, viewModel.resolveFailureOutcome())
    }

    @Test
    fun `resolveFailureOutcome reports checkout limit when every method is exhausted`() = runTest {
        stub(Triple("Upi", 0, false), Triple("Wallet", 2, true))

        assertEquals(FailureOutcome.CheckoutLimitReached, viewModel.resolveFailureOutcome())
    }

    @Test
    fun `resolveFailureOutcome blocks only the exhausted method and keeps cards open`() = runTest {
        stub(Triple("Card", 0, true), Triple("Wallet", 0, true), Triple("Upi", 1, false))

        val outcome = viewModel.resolveFailureOutcome()

        assertEquals(FailureOutcome.PaymentLimitReached(listOf("Card", "Upi")), outcome)
        assertEquals(FailureOutcome.ShowError, viewModel.resolveFailureOutcome())
    }

    @Test
    fun `a card with zero attempts is never blocked`() = runTest {
        stub(Triple("Card", 0, true), Triple("Upi", 2, false))

        assertEquals(FailureOutcome.ShowError, viewModel.resolveFailureOutcome())
    }

    @Test
    fun `resolveFailureOutcome picks up counts that changed between failures`() = runTest {
        stub(Triple("Upi", 1, false), Triple("Wallet", 2, false))
        assertEquals(FailureOutcome.ShowError, viewModel.resolveFailureOutcome())

        stub(Triple("Upi", 0, true), Triple("Wallet", 2, false))
        assertEquals(
            FailureOutcome.PaymentLimitReached(listOf("Card", "Wallet")),
            viewModel.resolveFailureOutcome()
        )
    }

    @Test
    fun `resolveFailureOutcome shows the error when the remaining API fails`() = runTest {
        mainScreenRepo.remainingAttemptsResult = ApiResponse.Loading

        assertEquals(FailureOutcome.ShowError, viewModel.resolveFailureOutcome())
    }

    @Test
    fun `blockedMethods holds the exhausted methods after a failure and never includes cards`() = runTest {
        stub(Triple("Card", 0, true), Triple("Wallet", 0, true), Triple("Upi", 1, false))

        viewModel.resolveFailureOutcome()

        assertEquals(setOf("wallet"), viewModel.blockedMethods.value)
    }

    @Test
    fun `resolveFailureOutcome keeps checkout open when only cards still have attempts`() = runTest {
        stub(Triple("Card", 2, false), Triple("Upi", 0, true), Triple("Wallet", 0, true))

        assertEquals(FailureOutcome.PaymentLimitReached(listOf("Card")), viewModel.resolveFailureOutcome())
    }

    @Test
    fun `resolveFailureOutcome reports checkout limit when cards are exhausted too`() = runTest {
        stub(Triple("Card", 0, true), Triple("Upi", 0, true))

        assertEquals(FailureOutcome.CheckoutLimitReached, viewModel.resolveFailureOutcome())
    }

    @Test
    fun `loadBlockedMethods maps every backend methodType to its UI key`() = runTest {
        stub(
            Triple("Upi", 0, false),
            Triple("Wallet", 0, false),
            Triple("NetBanking", 0, false),   // use the real backend string
            Triple("Emi", 0, false),
            Triple("BuyNowPayLater", 0, false),
            Triple("UpiOneTimeMandate", 0, false),
        )

        viewModel.loadBlockedMethods()

        assertEquals(
            setOf("upi", "wallet", "netbanking", "emi", "buynowpaylater", "upionetimemandate"),
            viewModel.blockedMethods.value
        )
    }

    @Test
    fun `loadBlockedMethods leaves nothing blocked when the API fails`() = runTest {
        mainScreenRepo.remainingAttemptsResult = ApiResponse.Loading

        viewModel.loadBlockedMethods()

        assertTrue(viewModel.blockedMethods.value.isEmpty())
    }

    @Test
    fun `RemainingAttempt is exhausted when blocked or out of attempts`() {
        assertTrue(RemainingAttempt("Upi", 0, false).isExhausted)
        assertTrue(RemainingAttempt("Upi", 2, true).isExhausted)
        assertTrue(!RemainingAttempt("Upi", 1, false).isExhausted)
    }
}
