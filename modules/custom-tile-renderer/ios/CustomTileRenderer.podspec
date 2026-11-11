Pod::Spec.new do |s|
  s.name           = 'CustomTileRenderer'
  s.version        = '1.0.0'
  s.summary        = 'Custom Tile Renderer Module'
  s.description    = 'Native On-demand Map Tile Server and Vector Geometry Renderer'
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
  s.frameworks = 'UIKit'
end
