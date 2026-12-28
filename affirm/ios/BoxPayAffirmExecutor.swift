import AffirmSDK
import UIKit
import cross_platform_sdk

/// Turns Affirm on in the BoxPay checkout. Without it, Affirm is not offered.
public enum BoxPayAffirm {

    /// Call when the app starts, before showing the checkout. Calling it again does nothing.
    public static func enable() {
        guard AffirmBridgeRegistry.shared.executor == nil else { return }
        AffirmBridgeRegistry.shared.executor = BoxPayAffirmExecutor()
    }
}

/// Opens Affirm for the BoxPay checkout and reports the result back to it.
final class BoxPayAffirmExecutor: NSObject, AffirmExecutor {

    // Set while a checkout is open
    private var callback: AffirmExecutorCallback?

    func launch(checkout: AffirmExecutorCheckout, callback: AffirmExecutorCallback) {
        guard self.callback == nil else {
            return callback.onFailure(message: "Affirm checkout is already open")
        }
        guard let presenter = topViewController() else {
            return callback.onFailure(message: "No view controller to present Affirm from")
        }
        self.callback = callback

        AffirmConfiguration.shared.configure(
            publicKey: checkout.publicKey,
            environment: checkout.isSandbox ? .sandbox : .production,
            merchantName: checkout.merchantName
        )

        let controller = AffirmCheckoutViewController(
            delegate: self,
            checkout: affirmCheckout(from: checkout),
            useVCN: true, // virtual card checkout, as on Android and web
            getReasonCodes: false
        )
        let navigation = UINavigationController(rootViewController: controller)
        // Full screen: a swipe-down dismiss would never reach the delegate
        navigation.modalPresentationStyle = .fullScreen
        presenter.present(navigation, animated: true)
    }

    private func affirmCheckout(from checkout: AffirmExecutorCheckout) -> AffirmCheckout {
        let address = checkout.address
        let items = checkout.items.map { item in
            AffirmItem(
                name: item.name,
                sku: item.sku,
                unitPrice: decimal(item.unitPrice),
                quantity: Int(item.quantity),
                url: URL(string: item.url)
            )
        }
        let shipping = AffirmShippingDetail(
            name: address.fullName,
            email: nil,
            phoneNumber: nil,
            line1: address.street1,
            line2: address.street2 ?? "",
            city: address.city,
            state: address.regionCode,
            zipCode: address.postalCode,
            countryCode: address.country
        )
        let result = AffirmCheckout(
            items: items,
            shipping: shipping,
            taxAmount: decimal(checkout.taxAmount),
            shippingAmount: decimal(checkout.shippingAmount),
            discounts: nil,
            metadata: nil,
            financingProgram: nil,
            orderId: checkout.orderId
        )
        result.totalAmount = decimal(checkout.totalAmount)
        result.billing = AffirmBillingDetail(
            name: address.fullName,
            email: nil,
            phoneNumber: nil,
            line1: address.street1,
            line2: address.street2,
            city: address.city,
            state: address.regionCode,
            zipCode: address.postalCode,
            countryCode: address.country
        )
        return result
    }

    private func decimal(_ value: Double) -> NSDecimalNumber {
        NSDecimalNumber(string: String(value))
    }

    private func topViewController() -> UIViewController? {
        let window = UIApplication.shared.connectedScenes
            .compactMap { $0 as? UIWindowScene }
            .flatMap { $0.windows }
            .first { $0.isKeyWindow }
        var top = window?.rootViewController
        while let presented = top?.presentedViewController { top = presented }
        return top
    }

    private func finish(_ controller: UIViewController, report: @escaping (AffirmExecutorCallback) -> Void) {
        guard let callback = callback else { return }
        self.callback = nil
        controller.dismiss(animated: true) { report(callback) }
    }
}

extension BoxPayAffirmExecutor: AffirmCheckoutDelegate {

    func checkout(_ checkoutViewController: AffirmCheckoutViewController, completedWithToken checkoutToken: String) {
        finish(checkoutViewController) { $0.onSuccess(checkoutToken: checkoutToken) }
    }

    // Only the token is used. Never log or store the card details.
    func vcnCheckout(_ checkoutViewController: UIViewController, completedWith creditCard: AffirmCreditCard) {
        let token = creditCard.checkoutToken
        finish(checkoutViewController) { $0.onSuccess(checkoutToken: token) }
    }

    func checkoutCancelled(_ checkoutViewController: UIViewController) {
        finish(checkoutViewController) { $0.onCancelled() }
    }

    func checkoutCancelled(
        _ checkoutViewController: AffirmCheckoutViewController,
        checkoutCanceledWithReason reasonCode: AffirmReasonCode
    ) {
        finish(checkoutViewController) { $0.onCancelled() }
    }

    func checkout(_ checkoutViewController: AffirmCheckoutViewController, didFailWithError error: Error) {
        finish(checkoutViewController) { $0.onFailure(message: error.localizedDescription) }
    }
}
