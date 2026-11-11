Pod::Spec.new do |s|
  s.name           = 'CustomShake'
  s.version        = '1.0.0'
  s.summary        = 'Custom Shake Module'
  s.description    = 'Custom Shake detection module using CoreMotion for iOS'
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
  s.frameworks = 'CoreMotion'
end
