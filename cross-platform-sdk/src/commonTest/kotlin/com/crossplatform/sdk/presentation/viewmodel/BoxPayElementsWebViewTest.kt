package com.crossplatform.sdk.presentation.viewmodel

import com.crossplatform.sdk.fakes.FakeCallUIAnalyticsRepo
import com.crossplatform.sdk.fakes.FakeCardScreenRepo
import com.crossplatform.sdk.fakes.FakeFetchStatusRepo
import com.crossplatform.sdk.fakes.FakeMainScreenRepo
import com.crossplatform.sdk.fakes.FakeOtherPaymentMethodRepo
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

@OptIn(ExperimentalCoroutinesApi::class)
class BoxPayElementsWebViewTest {

    private lateinit var viewModel: BoxPayElementsViewModel

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = BoxPayElementsViewModel(
            FakeMainScreenRepo(), FakeCardScreenRepo(), FakeCallUIAnalyticsRepo(),
            FakeFetchStatusRepo(), FakeOtherPaymentMethodRepo()
        )
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `opening the web view keeps the page`() {
        viewModel.setWebViewUrl.value = "https://bank.example.com/3ds"

        viewModel.setWebViewScreen(true)

        assertEquals("https://bank.example.com/3ds", viewModel.setWebViewUrl.value)
    }

    @Test
    fun `closing the web view clears the page so the next payment cannot reload it`() {
        viewModel.setWebViewUrl.value = "https://bank.example.com/3ds"
        viewModel.setWebViewHtml.value = "<html>3DS</html>"
        viewModel.setWebViewScreen(true)

        viewModel.setWebViewScreen(false)

        assertFalse(viewModel.showWebViewScreen.value)
        assertEquals("", viewModel.setWebViewUrl.value)
        assertEquals("", viewModel.setWebViewHtml.value)
    }
}
