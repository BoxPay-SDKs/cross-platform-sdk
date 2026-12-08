package com.crossplatform.sdk.presentation.viewmodel

import com.crossplatform.sdk.data.ApiResponse
import com.crossplatform.sdk.data.handler.CheckoutDetailsHandler
import com.crossplatform.sdk.data.model.CardPaymentMethod
import com.crossplatform.sdk.data.model.FetchCardDetails
import com.crossplatform.sdk.domain.model.SurchargeModel
import com.crossplatform.sdk.fakes.FakeCallUIAnalyticsRepo
import com.crossplatform.sdk.fakes.FakeCardScreenRepo
import com.crossplatform.sdk.fakes.FakeFetchStatusRepo
import com.crossplatform.sdk.fakes.FakeMainScreenRepo
import com.crossplatform.sdk.fakes.FakeOtherPaymentMethodRepo
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val VISA = "4111111111111111"
private const val MASTERCARD = "5555555555554444"
private const val AMEX = "378282246310005"
private const val BAD_AMEX = "378282246310006"

@OptIn(ExperimentalCoroutinesApi::class)
class CardChangeSurchargeTest {

    private lateinit var repo: FakeCardScreenRepo

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        CheckoutDetailsHandler.resetToDefault()
        CheckoutDetailsHandler.setAmount(100.0)
        CheckoutDetailsHandler.setSurchargeDetails(
            listOf(surcharge("VISA", 5.0), surcharge("Mastercard", 8.0))
        )
        repo = FakeCardScreenRepo()
    }

    @AfterTest
    fun tearDown() {
        CheckoutDetailsHandler.resetToDefault()
        Dispatchers.resetMain()
    }

    private fun surcharge(network: String, amount: Double) = SurchargeModel(
        applicableOn = "card", title = network, surchargeCode = network, network = network,
        classification = "", amount = amount, description = ""
    )

    private fun reply(brand: String) {
        repo.getCardDetailsResult = ApiResponse.Success(
            FetchCardDetails(
                paymentMethod = CardPaymentMethod(
                    id = "id", type = "Card", brand = brand, classification = ""
                ),
                methodEnabled = true
            ),
            responseCode = 200
        )
    }

    private fun holdReply(brand: String): CompletableDeferred<Unit> {
        val gate = CompletableDeferred<Unit>()
        repo.beforeCardDetailsReturns = { gate.await() }
        reply(brand)
        return gate
    }

    private fun cardVm() =
        CardScreenViewModel(repo, FakeFetchStatusRepo(), FakeCallUIAnalyticsRepo())

    private fun emiVm() = EMIScreenViewModel(
        FakeOtherPaymentMethodRepo(), repo, FakeCallUIAnalyticsRepo(), FakeFetchStatusRepo()
    )

    private fun componentsVm() = BoxPayElementsViewModel(
        FakeMainScreenRepo(), repo, FakeCallUIAnalyticsRepo(),
        FakeFetchStatusRepo(), FakeOtherPaymentMethodRepo()
    )

    private fun amount() = CheckoutDetailsHandler.checkoutDetails.amount

    @Test
    fun changingCardReplacesTheSurcharge() {
        val vm = cardVm()
        reply("VISA")
        vm.handleCardNumberChange(VISA, false)
        assertEquals(105.0, amount())

        reply("Mastercard")
        vm.handleCardNumberChange(MASTERCARD, false)
        assertEquals(108.0, amount())
    }

    @Test
    fun clearingTheFieldRemovesTheSurcharge() {
        val vm = cardVm()
        reply("VISA")
        vm.handleCardNumberChange(VISA, false)
        vm.handleCardNumberChange("", false)
        assertEquals(100.0, amount())
        assertTrue(vm.appliedSurcharge.value.isEmpty())
    }

    @Test
    fun amexThenVisaKeepsAllSixteenDigits() {
        val vm = cardVm()
        reply("AmericanExpress")
        vm.handleCardNumberChange(AMEX, false)
        reply("VISA")
        vm.handleCardNumberChange(VISA, false)
        assertEquals(VISA, vm.cardNumberText.value)
    }

    @Test
    fun emiChecksSixteenDigitsWhenTheLookupFails() {
        val vm = emiVm()
        repo.getCardDetailsResult = ApiResponse.Error(message = "not found")
        vm.handleCardNumberChange("", false)
        vm.handleCardNumberChange("4111111111111112", false)
        assertFalse(vm.cardNumberValid.value)
        assertTrue(vm.cardNumberError.value)
    }

    @Test
    fun emiChecksShortMaestroNumbers() {
        val vm = emiVm()
        reply("Maestro")
        vm.handleCardNumberChange("5018000000000", false) // 13 digits, bad checksum
        assertFalse(vm.cardNumberValid.value)
    }

    @Test
    fun emiResetsBothLengthLimitsWhenCleared() {
        val vm = emiVm()
        reply("Maestro")
        vm.handleCardNumberChange("5018000000009", false)
        vm.handleCardNumberChange("", false)
        assertEquals(16, vm.minCardNumberLength.value)
        assertEquals(19, vm.maxCardNumberLength.value)
    }

    @Test
    fun componentsFlowDropsTheOldSurcharge() {
        val vm = componentsVm()
        reply("VISA")
        vm.handleCardNumberChange(VISA, false)
        repo.getCardDetailsResult = ApiResponse.Error(message = "not found")
        vm.handleCardNumberChange(MASTERCARD, false)
        assertEquals(100.0, amount())
    }

    @Test
    fun cardIgnoresALateReplyForARemovedCard() {
        val vm = cardVm()
        val gate = holdReply("VISA")
        vm.handleCardNumberChange(VISA, false)
        vm.handleCardNumberChange("4111", false)
        gate.complete(Unit)
        assertTrue(vm.appliedSurcharge.value.isEmpty())
        assertEquals(100.0, amount())
        assertFalse(vm.cardNumberError.value)
        assertFalse(vm.cardValid.value)
    }

    @Test
    fun cardEnablesPayWhenALateReplyArrives() {
        val vm = cardVm()
        vm.cardExpiryText.value = "1230"
        vm.cardCvvText.value = "1234"
        vm.cardHolderNameText.value = "Test User"
        val gate = holdReply("AmericanExpress")
        vm.handleCardNumberChange(AMEX, false)
        assertFalse(vm.cardValid.value)
        gate.complete(Unit)
        assertFalse(vm.cardNumberError.value)
        assertTrue(vm.cardValid.value)
    }

    @Test
    fun cardShowsTheErrorWhenALateReplyArrives() {
        val vm = cardVm()
        val gate = holdReply("AmericanExpress")
        vm.handleCardNumberChange(BAD_AMEX, false)
        assertFalse(vm.cardNumberError.value)
        gate.complete(Unit)
        assertTrue(vm.cardNumberError.value)
        assertFalse(vm.cardValid.value)
    }

    @Test
    fun emiIgnoresALateReplyForARemovedCard() {
        val vm = emiVm()
        val gate = holdReply("VISA")
        vm.handleCardNumberChange(VISA, false)
        vm.handleCardNumberChange("4111", false)
        gate.complete(Unit)
        assertTrue(vm.appliedSurcharge.value.isEmpty())
        assertEquals(100.0, amount())
        assertFalse(vm.cardNumberError.value)
        assertFalse(vm.cardValid.value)
    }

    @Test
    fun emiEnablesPayWhenALateReplyArrives() {
        val vm = emiVm()
        vm.cardExpiryText.value = "1230"
        vm.cardCvvText.value = "1234"
        vm.cardHolderNameText.value = "Test User"
        val gate = holdReply("AmericanExpress")
        vm.handleCardNumberChange(AMEX, false)
        assertFalse(vm.cardValid.value)
        gate.complete(Unit)
        assertFalse(vm.cardNumberError.value)
        assertTrue(vm.cardValid.value)
    }

    @Test
    fun emiShowsTheErrorWhenALateReplyArrives() {
        val vm = emiVm()
        val gate = holdReply("AmericanExpress")
        vm.handleCardNumberChange(BAD_AMEX, false)
        assertFalse(vm.cardNumberError.value)
        gate.complete(Unit)
        assertTrue(vm.cardNumberError.value)
        assertFalse(vm.cardValid.value)
    }

    @Test
    fun componentsIgnoresALateReplyForARemovedCard() {
        val vm = componentsVm()
        val gate = holdReply("VISA")
        vm.handleCardNumberChange(VISA, false)
        vm.handleCardNumberChange("4111", false)
        gate.complete(Unit)
        assertTrue(vm.appliedSurcharge.value.isEmpty())
        assertEquals(100.0, amount())
        assertFalse(vm.cardNumberError.value)
        assertFalse(vm.cardValid.value)
    }

    @Test
    fun componentsEnablesPayWhenALateReplyArrives() {
        val vm = componentsVm()
        vm.cardExpiryText.value = "1230"
        vm.cardCvvText.value = "1234"
        vm.cardHolderNameText.value = "Test User"
        val gate = holdReply("AmericanExpress")
        vm.handleCardNumberChange(AMEX, false)
        assertFalse(vm.cardValid.value)
        gate.complete(Unit)
        assertFalse(vm.cardNumberError.value)
        assertTrue(vm.cardValid.value)
    }

    @Test
    fun componentsShowsTheErrorWhenALateReplyArrives() {
        val vm = componentsVm()
        val gate = holdReply("AmericanExpress")
        vm.handleCardNumberChange(BAD_AMEX, false)
        assertFalse(vm.cardNumberError.value)
        gate.complete(Unit)
        assertTrue(vm.cardNumberError.value)
        assertFalse(vm.cardValid.value)
    }

    @Test
    fun longNumberPastedIntoAnEmptyFieldIsNotCut() {
        val long = "6200000000000000003" // 19 digits
        repo.getCardDetailsResult = ApiResponse.Error(message = "not found")
        listOf(
            cardVm().also { it.handleCardNumberChange(long, false) }.cardNumberText.value,
            emiVm().also { it.handleCardNumberChange(long, false) }.cardNumberText.value,
            componentsVm().also { it.handleCardNumberChange(long, false) }.cardNumberText.value
        ).forEach { assertEquals(long, it) }
    }
}
