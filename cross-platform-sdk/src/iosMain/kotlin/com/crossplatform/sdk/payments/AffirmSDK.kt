@file:OptIn(ExperimentalForeignApi::class)

package com.crossplatform.sdk.payments

//import cocoapods.AffirmSDK.*
import com.crossplatform.sdk.domain.handler.AffirmExpressCheckoutConfig
import com.crossplatform.sdk.domain.handler.ExpressCheckoutPaymentRequest
import com.crossplatform.sdk.domain.handler.ExpressCheckoutPaymentResult
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSDecimalNumber
import platform.Foundation.NSError
import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import platform.UIKit.UIModalPresentationFullScreen
import platform.UIKit.UINavigationController
import platform.UIKit.UIViewController
import platform.darwin.NSObject

private const val FALLBACK_URL = "https://www.boxpay.tech"

// true = virtual card checkout (as on web), false = token checkout
private const val USE_VCN = true

internal object AffirmSDK {

    // Affirm holds its delegate weakly, so keep it alive until checkout closes.
//    private var activeDelegate: CheckoutDelegate? = null

    fun pay(
        request: ExpressCheckoutPaymentRequest,
        config: AffirmExpressCheckoutConfig,
        isSandbox: Boolean,
        onResult: (ExpressCheckoutPaymentResult) -> Unit
    ) {
//        if (activeDelegate != null) return fail(onResult, "Affirm checkout is already open")
//        if (config.items.isEmpty()) return fail(onResult, "Affirm checkout requires at least one line item")
//
//        var presenter = UIApplication.sharedApplication.keyWindow?.rootViewController
//            ?: return fail(onResult, "No view controller to present Affirm from")
//        while (true) presenter = presenter.presentedViewController ?: break
//
//        AffirmConfiguration.sharedInstance.configureWithPublicKey(
//            config.publicKey,
//            environment = if (isSandbox) AffirmEnvironment.AffirmEnvironmentSandbox
//            else AffirmEnvironment.AffirmEnvironmentProduction,
//            merchantName = config.merchantName
//        )
//
//        val items = config.items.mapIndexed { index, item ->
//            AffirmItem(
//                name = item.name,
//                SKU = "${item.sku.ifBlank { "item" }}-$index",
//                unitPrice = item.unitPrice.toDecimal(),
//                quantity = item.quantity.toLong(),
//                URL = NSURL.URLWithString(item.url?.takeIf { it.isNotBlank() } ?: FALLBACK_URL)
//            )
//        }
//
//        val address = config.shippingAddress
//        val shipping = AffirmShippingDetail.shippingDetailWithName(
//            address.fullName,
//            addressWithLine1 = address.street1,
//            line2 = address.street2.orEmpty(),
//            city = address.city,
//            state = address.regionCode,
//            zipCode = address.postalCode,
//            countryCode = address.country
//        )
//
//        val checkout = AffirmCheckout(
//            items,
//            shipping,
//            config.taxAmount.toDecimal(),
//            config.shippingAmount.toDecimal(),
//            null, // discounts
//            null, // metadata
//            null, // financingProgram
//            config.orderId.ifBlank { null }
//        )
//        checkout.totalAmount = request.amount.toDecimal()
//        checkout.billing = AffirmBillingDetail.billingDetailWithName(
//            address.fullName,
//            email = null,
//            phoneNumber = null,
//            addressWithLine1 = address.street1,
//            line2 = address.street2,
//            city = address.city,
//            state = address.regionCode,
//            zipCode = address.postalCode,
//            countryCode = address.country
//        )
//
//        val delegate = CheckoutDelegate { controller, result ->
//            activeDelegate = null
//            controller.dismissViewControllerAnimated(true) { onResult(result) }
//        }
//        activeDelegate = delegate
//
//        val checkoutController = AffirmCheckoutViewController(
//            delegate = delegate,
//            checkout = checkout,
//            useVCN = USE_VCN,
//            getReasonCodes = false
//        )
//        val navigation = UINavigationController(rootViewController = checkoutController)
//        // Full screen: a swipe-down dismiss would never reach the delegate
//        navigation.modalPresentationStyle = UIModalPresentationFullScreen
//        presenter.presentViewController(navigation, animated = true, completion = null)
    }

    private fun fail(onResult: (ExpressCheckoutPaymentResult) -> Unit, message: String) =
        onResult(ExpressCheckoutPaymentResult.Failure(message))

    private fun Double.toDecimal() = NSDecimalNumber(string = toString())

//    private class CheckoutDelegate(
//        private val finish: (UIViewController, ExpressCheckoutPaymentResult) -> Unit
//    ) : NSObject(), AffirmCheckoutDelegateProtocol {
//
//        override fun checkout(checkoutViewController: AffirmCheckoutViewController, completedWithToken: String) =
//            finish(checkoutViewController, ExpressCheckoutPaymentResult.Success(checkoutToken = completedWithToken))
//
//        override fun checkout(checkoutViewController: AffirmCheckoutViewController, didFailWithError: NSError) =
//            finish(checkoutViewController, ExpressCheckoutPaymentResult.Failure(didFailWithError.localizedDescription))
//
//        override fun checkoutCancelled(checkoutViewController: UIViewController) =
//            finish(checkoutViewController, ExpressCheckoutPaymentResult.Cancelled)
//
//        override fun checkoutCancelled(
//            checkoutViewController: AffirmCheckoutViewController,
//            checkoutCanceledWithReason: AffirmReasonCode
//        ) = finish(checkoutViewController, ExpressCheckoutPaymentResult.Cancelled)
//
//        // Only the token is used. Never log or store the card details.
//        override fun vcnCheckout(checkoutViewController: UIViewController, completedWithCreditCard: AffirmCreditCard) =
//            finish(
//                checkoutViewController,
//                ExpressCheckoutPaymentResult.Success(checkoutToken = completedWithCreditCard.checkoutToken)
//            )
//    }
}