Pod::Spec.new do |s|
  s.name           = 'CustomNetInfo'
  s.version        = '1.0.0'
  s.summary        = 'Custom NetInfo Module'
  s.description    = 'Lightweight native network information module for iOS'
  s.author         = 'Nguyen Minh Quan'
  s.homepage       = 'https://gitlab.com/minh-quannn/expo_code_base'
  s.platforms      = {
    :ios => '16.4',
    :tvos => '16.4'
  }
  s.source         = { git: '' }
  s.static_framework = true

  s.dependency 'ExpoModulesCore'

  s.pod_target_xcconfig = {
    'DEFINES_MODULE' => 'YES',
  }

  s.source_files = "**/*.{h,m,mm,swift,hpp,cpp}"
  s.frameworks = 'Network', 'CoreTelephony'
end
