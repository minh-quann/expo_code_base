Pod::Spec.new do |s|
  s.name           = 'CustomQRCode'
  s.version        = '0.1.0'
  s.summary        = 'Custom Native QR Code Generator View'
  s.description    = 'Native CoreImage QR Code Generator for iOS'
  s.author         = 'Nguyen Minh Quan'
  s.homepage       = 'https://gitlab.com/minh-quannn/expo_code_base'
  s.platforms      = { :ios => '16.4' }
  s.source         = { :git => '' }
  s.source_files   = '**/*.{h,m,mm,swift,hpp,cpp}'
  s.dependency 'ExpoModulesCore'
end
