# Expo React Native Base Template

A scalable, production-ready **Expo SDK 57 (React Native 0.86 / React 19)** codebase template combining **Feature-First Architecture**, native **Liquid Glass UI**, **React Native Skia GLSL Shaders**, a semantic **Light/Dark Design System**, and **21 custom cross-platform Expo Native Modules** (Android Kotlin & iOS Swift).

## Key Features

- **Framework & Runtime:** Expo SDK 57 (`expo@~57`), React Native `0.86.2`, React `19.2.3`, TypeScript `~6.0.3` (`strict: true`).
- **Liquid Glass System:**
  - Extended `expo-liquid-glass-native` (`v1.3.16` + `patch-package` Compose extensions) for Android API 31+ `RenderEffect` refraction & backdrop blur, paired with spring-animated iOS/fallback parity.
  - Ready-to-use native-backed components: [`LiquidGlassButton`](src/shared/components/buttons/LiquidGlassButton.tsx), [`ToggleSwitch`](src/shared/components/toggle/ToggleSwitch.tsx), [`LiquidGlassConfirmationModal`](src/shared/components/modal/LiquidGlassConfirmationModal.tsx), [`GlassCard`](src/shared/components/ui/GlassCard.tsx), and [`WaterdropToast`](src/shared/components/toast/WaterdropToast.tsx).
- **Skia GLSL Shaders:**
  - Three GPU-driven background effects powered by `@shopify/react-native-skia` & `react-native-reanimated`: `IridescentMeshBackground`, `GradientShaderBackground`, and `FloatingBubblesShader`.
- **Design System & Typography:**
  - Static **Google Sans Flex 120pt** font family across all 9 weights (`100` Thin to `900` Black, SIL Open Font License).
  - Automatic weight-to-font mapping via [`Text`](src/shared/components/typography/Text.tsx) and [`TextInput`](src/shared/components/typography/AppTextInput.tsx).
  - Semantic Light/Dark color tokens + Tailwind-style 25–950 color scales in [`src/styles/colors.ts`](src/styles/colors.ts).
- **State Management:** Zustand + `immer` middleware (`useSettingsStore`) with selector-driven re-renders, plus `@tanstack/react-query` configured at the app root.
- **21 Custom Expo Native Modules (`modules/`):**
  - **Media & Vision:** `custom-camera-stream` (WebRTC shared EGL), `custom-dav-converter` (DHAV -> MP4 MediaCodec/MediaMuxer), `custom-pcm-player` (AudioTrack/AudioRecord + hardware AEC), `custom-sound-player`, `custom-image-cropper`, `custom-background-remover` (ML Kit Subject Segmentation / Apple Vision), `custom-qr-code`, `custom-tile-renderer` (embedded `127.0.0.1` Slippy GeoJSON PNG server), `native-wheel-picker`.
  - **Files & Documents:** `custom-fs`, `custom-document-picker`, `custom-file-viewer`, `custom-inline-pdf` (PdfRenderer / PDFKit).
  - **Network & Security:** `custom-sse-client` (OkHttp SSE `readTimeout=0` / URLSession), `custom-netinfo`, `custom-crypto` (SHA-256 / HMAC-SHA256), `custom-app-update`.
  - **Hardware & Sensors:** `scale-ble` (Nordic UART BLE GATT telemetry), `custom-device-info`, `custom-orientation`, `custom-shake`.

## Getting Started

```bash
# 1. Install dependencies & apply Liquid Glass + Nitro patches cleanly
npm install

# 2. Verify TypeScript & ESLint
npm run typecheck
npm run lint

# 3. Generate native Android / iOS projects with all 21 local Expo modules autolinked
npx expo prebuild --clean

# 4. Run development client (choose target platform)
npx expo run:android
npx expo run:ios
```

## Directory Structure Overview

```text
expo_code_base/
├── App.tsx                       # Root shell (GestureHandler, SafeArea, QueryClient, Theme, Toast)
├── app.config.ts                 # Dynamic Expo config & plugins (expo-liquid-glass-native)
├── patches/                      # patch-package patches (Liquid Glass & Nitro Modules)
├── modules/                      # 21 standalone cross-platform Expo Modules (Kotlin & Swift)
└── src/
    ├── app/navigation/           # Root navigator & floating GlassTabBar
    ├── assets/fonts/             # GoogleSansFlex120pt-* static weights + OFL.txt
    ├── core/
    │   ├── config/               # Theme bundle export
    │   └── store/                # Zustand + immer global settings store
    ├── features/
    │   └── showcase/             # Interactive demo screens (Liquid Glass, Design System, Modules)
    ├── shared/
    │   ├── components/           # Buttons, Toggle, Toast, Modal, GlassCard, Skia Shaders, Type
    │   ├── hooks/                # Reusable hooks (usePreventDoubleTap)
    │   └── utils/                # Haptics & sound cue helpers
    └── styles/                   # Colors (Light/Dark), typography, spacing, radii, shadows, context
```

## AI-Ready Documentation

Using an AI coding assistant? Point it directly to [`CODEBASE_GUIDE.md`](CODEBASE_GUIDE.md) at the repository root for strict TypeScript, styling, navigation, and native module conventions.
