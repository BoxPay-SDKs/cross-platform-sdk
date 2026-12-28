# Optional Affirm add-on. Merchants install it next to CrossPlatformSDK only if they want Affirm;
# it brings in Affirm's own SDK. See affirm/README.md.
# Release it after the CrossPlatformSDK of the same version. It is built from the Git tag.
Pod::Spec.new do |s|
  s.name = 'CrossPlatformSDKAffirm'
  s.version = '1.0.5-beta1'

  s.summary = 'Affirm for the BoxPay Cross Platform SDK'
  s.homepage = 'https://github.com/BoxPay-SDKs/cross-platform-sdk'

  s.license = { :type => 'MIT' }
  s.authors = { 'BoxPay' => 'ishika.bansal@boxpay.tech' }

  s.source = { :git => 'https://github.com/BoxPay-SDKs/cross-platform-sdk.git', :tag => s.version.to_s }
  s.source_files = 'affirm/ios/*.swift'

  s.platform = :ios, '15.0'
  s.swift_version = '5.0'
  s.static_framework = true

  s.dependency 'CrossPlatformSDK', s.version.to_s
  s.dependency 'AffirmSDK', '>= 5.0.41', '< 7.0'
end
