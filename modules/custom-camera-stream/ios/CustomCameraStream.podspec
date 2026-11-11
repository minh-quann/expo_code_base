Pod::Spec.new do |s|
  s.name           = 'CustomCameraStream'
  s.version        = '0.1.0'
  s.summary        = 'Custom Native WebRTC Stream View for Camera'
  s.description    = 'Lightweight WHEP WebRTC Stream View for Expo React Native'
  s.author         = 'Nguyen Minh Quan'
  s.homepage       = 'https://gitlab.com/minh-quannn/expo_code_base'
  s.platforms      = { :ios => '16.4' }
  s.source         = { :git => '' }
  s.source_files   = '**/*.{h,m,mm,swift,hpp,cpp}'
  s.dependency 'ExpoModulesCore'
  s.dependency 'JitsiWebRTC', '~> 124.0.0'
end
