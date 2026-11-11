# Expo Code Base Guide

## Architecture Overview

This template follows a **Feature-First** structure built on **Expo SDK 57** (`react-native@0.86.2`, `react@19.2.3`) with TypeScript strict mode enabled.

### Core Stack

- **Navigation:** `@react-navigation/native` + `@react-navigation/bottom-tabs` (`src/app/navigation/AppNavigator.tsx`)
- **State & Server Cache:** `zustand` + `immer` middleware (`src/core/store/`), `@tanstack/react-query`
- **Graphics & UI Effects:** `expo-liquid-glass-native` (patched Compose `RenderEffect` refraction on Android, spring fallback on iOS), `@shopify/react-native-skia` (`GLSL RuntimeEffect` shaders), `react-native-reanimated` (`4.5.x`), `react-native-gesture-handler`
- **Storage & Performance:** `react-native-mmkv`, `react-native-nitro-modules`
- **Native Bridges:** 21 self-contained Expo Modules under `modules/` autolinked via `expo-modules-autolinking`

## Directory Structure

- `modules/`: Standalone Kotlin (`com.minhquan.expobase.*`) and Swift Expo Modules exposing native hardware, media, crypto, BLE, PDF, file system, and network primitives via TypeScript wrappers.
- `patches/`: `patch-package` diffs applied automatically during `postinstall`, notably extending `expo-liquid-glass-native` with `LiquidButtonView`, `LiquidToggleView`, `LiquidConfirmationModalView`, and `BottomTabsContentView`.
- `src/styles/`: Design tokens (`colors.ts` light + `darkTheme`, `typography.ts`, `spacing.ts`, `borderRadius.ts`, `shadows.ts`, `sizes.ts`, `layout.ts`, `themeContext.ts`).
- `src/core/`: Global store slices (`useSettingsStore`) and combined theme config.
- `src/shared/`: Domain-agnostic reusable UI components, hooks (`usePreventDoubleTap`), and utilities (`haptics`, `sounds`).
- `src/features/`: Self-contained feature folders containing feature-specific `components/`, `screens/`, `data/`, and `types/`.

## Coding Guidelines (For AI & Developers)

1. **Strict TypeScript (`no any`)**: Never use `any`. Define explicit `interface` or `type` definitions, or use `unknown` with runtime narrowing.
2. **Path Aliases Only**: Always import using `@/` (`./src/*`) or `@modules/` (`./modules/*`). Never use deep relative imports (`../../`).
3. **Typography Components**: Always import `Text` from `@/shared/components/typography/Text` and `TextInput` from `@/shared/components/typography/AppTextInput` instead of raw `react-native` primitives. They map `fontWeight` (`100`–`900`) automatically to the static `GoogleSansFlex120pt-*` TTF files.
4. **No `lineHeight` Property**: Never specify `lineHeight` in typography or text styles to prevent vertical clipping across custom `GoogleSansFlex120pt` metrics on Android/iOS.
5. **Theme & Colors**: Never hardcode hex values in feature screens or components. Consume `const theme = useAppTheme()` from `@/styles/themeContext` so all views react automatically to Light/Dark mode toggles.
6. **Zustand Selectors + Immer**: Always read store values with granular selectors (`useSettingsStore(state => state.isDarkMode)`) and perform mutations inside `immer` actions.
7. **Liquid Glass Platform Parity**: Native `LiquidButtonView`, `LiquidToggleView`, and `LiquidConfirmationModalView` delegate to Jetpack Compose Liquid Glass on Android (API 31+ uses `RenderEffect` refraction; older Android and iOS render matching spring-physics fallback views).

## Custom Native Module Index (`@modules/*`)

| Category | Modules |
| :--- | :--- |
| **Media & Audio** | `custom-camera-stream`, `custom-dav-converter`, `custom-pcm-player`, `custom-sound-player`, `custom-image-cropper` |
| **Native UI & ML** | `custom-background-remover`, `custom-qr-code`, `custom-tile-renderer`, `native-wheel-picker` |
| **Files & PDF** | `custom-fs`, `custom-document-picker`, `custom-file-viewer`, `custom-inline-pdf` |
| **Network & Security** | `custom-sse-client`, `custom-netinfo`, `custom-crypto`, `custom-app-update` |
| **Hardware & BLE** | `scale-ble`, `custom-device-info`, `custom-orientation`, `custom-shake` |
