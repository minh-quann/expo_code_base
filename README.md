# 🚀 Expo React Native Base Template (`expo_code_base`)

Bộ mã nguồn nền tảng (**Codebase Template**) chuẩn sản xuất trên **Expo SDK 57 (React Native 0.86 / React 19)** theo kiến trúc **Feature-First**, tích hợp sẵn hệ thống **Liquid Glass UI**, **GPU Skia GLSL Shaders**, **Design System (Google Sans Flex + Light/Dark Theme)** và **21 Custom Expo Native Modules** (Android Kotlin & iOS Swift).

---

## 📌 Mục lục

1. [Công nghệ cốt lõi](#-công-nghệ-cốt-lõi)
2. [Yêu cầu môi trường & Cài đặt](#-yêu-cầu-môi-trường--cài-đặt)
3. [Cấu trúc thư mục](#-cấu-trúc-thư-mục)
4. [Path Aliases (@/ & @modules/)](#-path-aliases--modules)
5. [Hệ thống Liquid Glass & Skia Shaders](#-hệ-thống-liquid-glass--skia-shaders)
6. [Design System (Màu sắc & Typography)](#-design-system-màu-sắc--typography)
7. [Danh mục 21 Custom Native Modules](#-danh-muc-21-custom-native-modules)
8. [Quản lý State & Tiện ích](#-quản-lý-state--tiện-ích)
9. [Các màn hình Showcase đi kèm](#-các-màn-hình-showcase-đi-kèm)
10. [Quy chuẩn Code & Tài liệu cho AI](#-quy-chuẩn-code--tài-liệu-cho-ai)

---

## 🛠 Công nghệ cốt lõi

| Thành phần | Thư viện / Phiên bản | Vai trò |
| :--- | :--- | :--- |
| **Core Runtime** | `expo` (`^57.0.0`), `react-native` (`0.86.2`), `react` (`19.2.3`) | Nền tảng Expo SDK 57 + New Architecture / Hermes |
| **Ngôn ngữ** | `typescript` (`~6.0.3`, `strict: true`) | Kiểm tra kiểu nghiêm ngặt (cấm `any`) |
| **Liquid Glass** | `expo-liquid-glass-native` (`1.3.16` + `patch-package`) | Hiệu ứng khúc xạ kính Jetpack Compose (`RenderEffect`) + fallback iOS |
| **Shader & Đồ họa** | `@shopify/react-native-skia` (`2.6.2`), `react-native-svg` (`^15.15.0`) | Shader nền GLSL 60fps+, render vector |
| **Animation & Gesture** | `react-native-reanimated` (`4.5.1`), `react-native-gesture-handler` (`~2.32.0`) | Chuyển động spring physics & vuốt chạm mượt mà |
| **State Management** | `zustand` (`^4.5.7`) + `immer` (`^11.1.3`), `@tanstack/react-query` (`^5.17.0`) | State toàn cục bất biến + server cache |
| **Navigation** | `@react-navigation/native` (`^7.2.2`), `bottom-tabs` (`^7.18.2`) | Điều hướng đa màn hình + Floating `GlassTabBar` |
| **Native Storage** | `react-native-mmkv` (`^4.3.2`), `react-native-nitro-modules` (`0.35.10`) | Lưu trữ key-value đồng bộ tốc độ cao |
| **Native Modules** | 21 module cục bộ trong `modules/` (`expo-modules-core`) | Tự động autolink bởi `expo-modules-autolinking` |

---

## ⚙️ Yêu cầu môi trường & Cài đặt

### 1. Yêu cầu hệ thống
- **Node.js** `>= 20` và **npm**
- **Android Studio / JDK 17** (nếu build Android)
- **Xcode & CocoaPods** (nếu build iOS trên macOS)

### 2. Các bước khởi chạy dự án

```bash
# 1. Cài đặt toàn bộ dependencies
# Script postinstall sẽ tự động chạy `patch-package` để vá expo-liquid-glass-native & react-native-nitro-modules
npm install

# 2. Kiểm tra TypeScript và ESLint trước khi chạy
npm run typecheck
npm run lint

# 3. Tạo thư mục native android/ & ios/ đồng thời autolink toàn bộ 21 modules cục bộ
npx expo prebuild --clean

# 4. Build và chạy Development Client trên thiết bị/máy ảo
npx expo run:android
# hoặc trên macOS cho iOS:
npx expo run:ios
```

### 3. Các NPM Scripts có sẵn

| Lệnh | Mô tả |
| :--- | :--- |
| `npm start` | Khởi chạy Metro Bundler (`expo start`) |
| `npm run android` | Build & chạy Dev Client trên Android (`expo run:android`) |
| `npm run ios` | Build & chạy Dev Client trên iOS (`expo run:ios`) |
| `npm run prebuild` | Tạo lại sạch thư mục native `android/` & `ios/` (`expo prebuild --clean`) |
| `npm run typecheck` | Kiểm tra lỗi TypeScript toàn dự án (`tsc --noEmit`) |
| `npm run lint` | Kiểm tra ESLint chặt chẽ với `--max-warnings=0` |
| `npm run format` | Format code toàn bộ `src/` theo `.prettierrc.js` |

> **Lưu ý về Font & Native Modules:** Dự án sử dụng font tĩnh trong `src/assets/fonts/` (đã khai báo ở `react-native.config.js`) và 21 Native Modules viết bằng Kotlin/Swift. Do đó ứng dụng **cần build bằng Development Client (`npx expo prebuild --clean` + `npx expo run:android` / `run:ios`)**, không chạy đầy đủ tính năng native trên Expo Go thuần.

---

## 📁 Cấu trúc thư mục

```text
expo_code_base/
├── App.tsx                       # Root shell (GestureHandler, SafeArea, QueryClient, Theme, WaterdropToast)
├── app.config.ts                 # Cấu hình Expo động + plugins (expo-liquid-glass-native, build-properties)
├── babel.config.js               # Alias module-resolver + worklets-core + reanimated plugin
├── metro.config.js               # SVG transformer + chặn metro quét thư mục build native (.gradle/.cxx)
├── react-native.config.js        # Khai báo liên kết thư mục font ./src/assets/fonts
├── eslint.config.js              # ESLint 9 flat config (cấm explicit any, kiểm tra react-hooks)
├── tsconfig.json                 # TypeScript strict + path aliases (@/*, @modules/*)
├── CODEBASE_GUIDE.md             # Tài liệu quy chuẩn kiến trúc dành cho Developer & AI Assistant
├── README.md                     # Tài liệu hướng dẫn chi tiết này
├── patches/                      # Các bản vá patch-package tự động áp dụng khi npm install
│   ├── expo-liquid-glass-native+1.3.16.patch
│   └── react-native-nitro-modules+0.35.10.patch
├── modules/                      # 21 Custom Expo Native Modules độc lập (Kotlin + Swift + TypeScript)
└── src/
    ├── app/
    │   └── navigation/
    │       └── AppNavigator.tsx  # Bottom Tab Navigator với Floating GlassTabBar
    ├── assets/
    │   └── fonts/                # 9 file font GoogleSansFlex120pt-* + giấy phép OFL.txt
    ├── core/
    │   ├── config/
    │   │   └── theme.ts          # Object theme tổng hợp tokens
    │   └── store/
    │       └── settingsStore.ts  # Zustand + Immer store quản lý Dark Mode, Glass, Shader, Haptics
    ├── features/
    │   └── showcase/             # Các màn hình demo trực quan toàn bộ tính năng của template
    │       ├── components/       # ShowcaseHeader, ShaderBackdrop
    │       ├── data/             # Metadata catalog cho cả 21 native modules
    │       ├── screens/          # LiquidGlassScreen, DesignSystemScreen, NativeModulesScreen
    │       └── types/            # Interface TypeScript strict cho showcase
    ├── shared/
    │   ├── components/           # UI dùng chung: Button, LiquidGlassButton, ToggleSwitch, Modal, Toast, Shaders...
    │   ├── hooks/                # usePreventDoubleTap
    │   └── utils/                # haptics.ts, sounds.ts
    └── styles/                   # colors.ts (Light & darkTheme), typography.ts, spacing.ts, borderRadius.ts, shadows.ts...
```

---

## 🔗 Path Aliases (`@/` & `@modules/`)

Dự án cấu hình đồng bộ alias trong cả `tsconfig.json` và `babel.config.js`. **Luôn dùng alias thay vì đường dẫn tương đối (`../../`):**

| Alias | Trỏ tới | Ví dụ import |
| :--- | :--- | :--- |
| `@/*` | `./src/*` | `import { useAppTheme } from '@/styles/themeContext';` |
| `@/app/*` | `./src/app/*` | `import { AppNavigator } from '@/app/navigation/AppNavigator';` |
| `@/features/*` | `./src/features/*` | `import { LiquidGlassScreen } from '@/features/showcase/screens/LiquidGlassScreen';` |
| `@/shared/*` | `./src/shared/*` | `import { Text, GlassCard } from '@/shared/components';` |
| `@/core/*` | `./src/core/*` | `import { useSettingsStore } from '@/core/store/settingsStore';` |
| `@/assets/*` | `./src/assets/*` | Tài nguyên nội bộ trong `src/assets/` |
| `@/styles/*` | `./src/styles/*` | `import { spacing, borderRadius } from '@/styles';` |
| `@modules/*` | `./modules/*` | `import CustomCrypto from '@modules/custom-crypto/src';` |

---

## 🫧 Hệ thống Liquid Glass & Skia Shaders

### 1. Kiến trúc Liquid Glass đa nền tảng
Bản vá [`patches/expo-liquid-glass-native+1.3.16.patch`](patches/expo-liquid-glass-native+1.3.16.patch) mở rộng package gốc với 4 native view viết bằng Jetpack Compose:
- `LiquidButtonView` — nút dạng capsule hỗ trợ blur nền, khúc xạ thấu kính (`lensX`, `lensY`), highlights tương tác và trạng thái disabled/loading.
- `LiquidToggleView` — công tắc gạt phóng đại giọt kính khi nhấn giữ (`pressedScale`, `trackWidth`, `trackHeight`, `thumbWidth`, `thumbHeight`). Đã được bổ sung đầy đủ TypeScript `.tsx` & `.d.ts`.
- `LiquidConfirmationModalView` — hộp thoại xác nhận hiệu ứng kính vị trí `bottom` hoặc `center`.
- `BottomTabsContentView` — thanh tab bottom dạng Liquid Glass native cho Android.

**Cơ chế tương thích thiết bị:**
- **Android API >= 31 (Android 12+):** Chạy hiệu ứng blur + lens refraction thực thụ bằng `RenderEffect` trên Jetpack Compose.
- **Android < 31 & iOS:** Tự động fallback sang giao diện kính bán trong suốt (`theme.glass.*`) kèm spring animation để đảm bảo thẩm mỹ đồng nhất và không crash trên máy cấu hình cũ.

### 2. Các Component UI kính & thông báo có sẵn (`@/shared/components`)

- **`LiquidGlassButton`**: Capsule button tích hợp loading spinner, haptic, hỗ trợ tùy biến `tint`, `blurRadius`, `lensX`, `lensY`, `containerBackgroundColor`.
- **`ToggleSwitch` (`AppToggle`)**: Công tắc tự chuyển đổi giữa `LiquidToggleView` native và fallback animated track/thumb mượt mà.
- **`LiquidGlassConfirmationModal`**: Modal xác nhận hỗ trợ async `onConfirm`, tự động chống bấm đúp (`usePreventDoubleTap`) và bắn `WaterdropToast` khi hoàn thành.
- **`WaterdropToast` (`Toast` / `waterdropToast`)**: Hệ thống thông báo nổi morphing từ hình giọt nước tròn sang thanh pill, hỗ trợ các trạng thái `success`, `error`, `info`, `update_progress` (có thanh tiến trình %), vuốt lên để đóng bằng `Gesture.Pan`.
- **`GlassCard`**: Container nền kính đồng bộ với `theme.glass.surfaceBg` và `theme.glass.surfaceBorder`.

### 3. Bộ 3 GPU Skia Shaders (`@/shared/components`)
Được kết xuất qua `@shopify/react-native-skia` (`Canvas` + `Skia.RuntimeEffect.Make`) đồng bộ biến `time` theo `useSharedValue` của Reanimated và tự thích nghi chế độ Sáng/Tối (`isDark` uniform):

- **`IridescentMeshBackground`**: Lưới màu ngọc trai biến dạng đa tầng kết hợp specular gloss và `<Blur />`.
- **`GradientShaderBackground`**: Shader domain-warping chuyển sắc mềm với vignette biên.
- **`FloatingBubblesShader`**: Các khối bọt nổi chuyển động nhẹ nhàng làm nền dịu mắt.
- **`ShaderBackdrop`**: Wrapper mẫu trong showcase tự động đổi shader dựa trên `shaderPreset` trong `useSettingsStore`.

---

## 🎨 Design System (Màu sắc & Typography)

### 1. Bảng màu Light / Dark (`src/styles/colors.ts`)
- Hỗ trợ đầy đủ **Light (`colors`)** và **Dark (`darkTheme`)**, cung cấp qua `AppThemeContext` và hook `useAppTheme()`.
- **Dải màu chi tiết 25 → 950:** `gray`, `volcano`, `magenta`, `teal`, `cyan`, `pink`, `red`, `yellow`, `brown`.
- **Semantic Tokens:** `primary`, `secondary`, `success`, `warning`, `error`, `info`, `background`, `backgroundPrimary`, `backgroundSecondary`, `text`, `textSecondary`, `textTertiary`, `border`, `status.*`, `skeleton.*`, `glass.*`.

### 2. Bộ font Google Sans Flex 120pt (`src/assets/fonts/`)
Bao gồm đầy đủ **9 trọng lượng tĩnh** kèm file bản quyền mở [`OFL.txt`](src/assets/fonts/OFL.txt):
- `100` (`Thin`) • `200` (`ExtraLight`) • `300` (`Light`) • `400` (`Regular`) • `500` (`Medium`) • `600` (`SemiBold`) • `700` (`Bold`) • `800` (`ExtraBold`) • `900` (`Black`)

Sử dụng **`Text`** (`@/shared/components/typography/Text`) và **`TextInput`** (`@/shared/components/typography/AppTextInput`) để tự động chuyển `fontWeight: '600'` → `fontFamily: 'GoogleSansFlex120pt-SemiBold'` trên cả Android và iOS.

> ⚠️ **Quy tắc quan trọng:** **Tuyệt đối không dùng `lineHeight`** trên `Text` / `TextInput` khi dùng bộ font `GoogleSansFlex120pt` để tránh hiện tượng mất dấu tiếng Việt hoặc cắt xén chiều cao chữ trên Android.

---

## 📦 Danh mục 21 Custom Native Modules

Tất cả các module nằm trong `modules/`, sử dụng namespace Android `com.minhquan.expobase.*` và hỗ trợ cả **Android (Kotlin)** lẫn **iOS (Swift)**.

### Nhóm 1: Media, Audio & Video (5 modules)

| Module | Thư mục | Nền tảng | Công nghệ lõi & Chức năng |
| :--- | :--- | :--- | :--- |
| **CustomCameraStream** | `modules/custom-camera-stream` | Android / iOS | WebRTC Video View dùng chung `EglBase`, có cơ chế giữ surface (`Grace Period 5000ms`) tránh crash/nháy đen khi chuyển màn hình. |
| **CustomDavConverter** | `modules/custom-dav-converter` | Android / iOS | Tự parse khung nhị phân `DHAV`, trích xuất `H.264/HEVC` Annex-B (`VPS/SPS/PPS`) và remux trực tiếp sang `.mp4` qua `MediaCodec`/`MediaMuxer`. |
| **CustomPcmPlayer** | `modules/custom-pcm-player` | Android / iOS | Phát & thu PCM audio 2 chiều độ trễ thấp (`AudioTrack`/`AudioRecord` & `AVAudioEngine`), hỗ trợ khử vọng phần cứng (`AcousticEchoCanceler`). |
| **CustomSoundPlayer** | `modules/custom-sound-player` | Android / iOS | Preload và phát âm thanh phản hồi UI (`SoundPool` / `MediaPlayer` / `AVAudioPlayer`) gọn nhẹ. |
| **CustomImageCropper** | `modules/custom-image-cropper` | Android / iOS | Cắt ảnh độ phân giải cao an toàn bộ nhớ (`BitmapRegionDecoder`), tự động chuẩn hóa xoay EXIF. |

### Nhóm 2: Native UI & Machine Learning (4 modules)

| Module | Thư mục | Nền tảng | Công nghệ lõi & Chức năng |
| :--- | :--- | :--- | :--- |
| **CustomBackgroundRemover** | `modules/custom-background-remover` | Android / iOS | Tách nền ảnh trực tiếp trên thiết bị bằng **Google ML Kit Subject Segmentation** (Android) và **Apple Vision** (iOS), hỗ trợ cắt gọn viền trong suốt (`trimPadding`). |
| **CustomQRCode** | `modules/custom-qr-code` | Android / iOS | Render View QR Code sắc nét (`ZXing` / `CoreImage`), hỗ trợ chèn logo bo góc ở giữa, xuất Base64 và lưu thẳng ra file ảnh. |
| **CustomTileRenderer** | `modules/custom-tile-renderer` | Android / iOS | Server HTTP nhúng nội bộ (`127.0.0.1`, pool 4 luồng) rasterize polygon GeoJSON thành tile bản đồ Slippy PNG `256x256` kèm bộ nhớ đệm `LruCache`. |
| **NativeWheelPicker** | `modules/native-wheel-picker` | Android / iOS | Con lăn chọn giá trị thuần native (`NumberPicker` / `UIPickerView`). |

### Nhóm 3: Files & Documents (4 modules)

| Module | Thư mục | Nền tảng | Công nghệ lõi & Chức năng |
| :--- | :--- | :--- | :--- |
| **CustomFS** | `modules/custom-fs` | Android / iOS | Hệ thống file thay thế gọn nhẹ: đọc/ghi chuỗi & base64, `stat`, `readDir`, `mkdir`, `unlink`, scan thư viện ảnh và tải file theo dõi tiến độ (`downloadFile`). |
| **CustomDocumentPicker** | `modules/custom-document-picker` | Android / iOS | Trình chọn tài liệu hệ thống (SAF / `UIDocumentPicker`), lọc theo MIME và sao chép tạm cục bộ để đọc ổn định. |
| **CustomFileViewer** | `modules/custom-file-viewer` | Android / iOS | Mở file PDF, bảng tính, văn bản bằng ứng dụng hệ thống qua `FileProvider` (Android) / `QLPreviewController` (iOS). |
| **CustomInlinePdf** | `modules/custom-inline-pdf` | Android / iOS | Trình xem PDF nhúng trực tiếp trong màn hình bằng `PdfRenderer` / `PDFKit`, hỗ trợ zoom và sự kiện chuyển trang. |

### Nhóm 4: Network & Security (4 modules)

| Module | Thư mục | Nền tảng | Công nghệ lõi & Chức năng |
| :--- | :--- | :--- | :--- |
| **CustomSseClient** | `modules/custom-sse-client` | Android / iOS | Client Server-Sent Events (`OkHttp EventSource` với `readTimeout = 0` & `URLSession`), tự động reconnect và chuẩn `EventSource`. |
| **CustomNetInfo** | `modules/custom-netinfo` | Android / iOS | Theo dõi trạng thái kết nối mạng (`ConnectivityManager` / `NWPathMonitor`), kèm hook `useNetInfo` và `addEventListener`. |
| **CustomCrypto** | `modules/custom-crypto` | Android / iOS | Băm dữ liệu đồng bộ `sha256` và ký xác thực `hmacSha256` Base64 thông qua `javax.crypto` / `CommonCrypto`. |
| **CustomAppUpdate** | `modules/custom-app-update` | Android / iOS | Kiểm tra và kích hoạt cập nhật trong ứng dụng Google Play (`AppUpdateManager`) và tra cứu phiên bản iTunes Store. |

### Nhóm 5: Hardware, Sensors & BLE (4 modules)

| Module | Thư mục | Nền tảng | Công nghệ lõi & Chức năng |
| :--- | :--- | :--- | :--- |
| **ScaleBleModule** | `modules/scale-ble` | Android / iOS | Giao tiếp Bluetooth Low Energy GATT theo chuẩn **Nordic UART Service (`6E40...`)**, gom buffer JSON gói tin cân/cảm biến thời gian thực và giữ sáng màn hình. |
| **CustomDeviceInfo** | `modules/custom-device-info` | Android / iOS | Lấy thông tin phiên bản app, build number, hãng, model, RAM vật lý, kiểm tra máy ảo (`isEmulator`) và device ID. |
| **CustomOrientation** | `modules/custom-orientation` | Android / iOS | Khóa/mở hướng xoay màn hình (`lockToPortrait`, `lockToLandscape`, `unlockAllOrientations`) và lắng nghe cảm biến xoay. |
| **CustomShake** | `modules/custom-shake` | Android / iOS | Phát hiện thao tác lắc thiết bị từ gia tốc kế tuyến tính để mở menu debug hoặc gửi phản hồi nhanh. |

### Ví dụ sử dụng nhanh Custom Native Module

```typescript
import CustomCrypto from '@modules/custom-crypto/src';
import DeviceInfo from '@modules/custom-device-info/src';
import { DocumentDirectoryPath, exists } from '@modules/custom-fs/src';

// 1. Mã hóa / băm đồng bộ bằng Native Crypto
const hashHex = CustomCrypto.sha256('payload_can_xac_thuc');

// 2. Lấy thông tin phần cứng
const model = DeviceInfo.getModel();
const totalRamBytes = await DeviceInfo.getTotalMemory();

// 3. Kiểm tra đường dẫn thư mục tài liệu
const docReady = await exists(DocumentDirectoryPath);
```

---

## 🧠 Quản lý State & Tiện ích

- **Store cài đặt toàn cục (`src/core/store/settingsStore.ts`):**
  - Quản lý `isDarkMode`, `liquidGlassEnabled`, `liquidGlassToggleEnabled`, `hapticEnabled`, `soundEnabled`, `shaderPreset` (`'iridescent' | 'gradient' | 'bubbles'`).
  - Viết bằng **Zustand + Immer**, luôn truy cập bằng selector:
    ```typescript
    const isDarkMode = useSettingsStore(state => state.isDarkMode);
    const setDarkMode = useSettingsStore(state => state.setDarkMode);
    ```
- **Haptics (`src/shared/utils/haptics.ts`):** Tự động đồng bộ theo cờ `hapticEnabled` trong store và bỏ qua an toàn trên máy ảo không hỗ trợ rung.
- **Sounds (`src/shared/utils/sounds.ts`):** Kết nối an toàn với `@modules/custom-sound-player/src`, đồng bộ theo cờ `soundEnabled`.
- **Hooks (`src/shared/hooks/usePreventDoubleTap.ts`):** Bảo vệ các thao tác async/modal khỏi bấm liên tiếp nhiều lần.

---

## 📱 Các màn hình Showcase đi kèm

Ứng dụng mặc định đi kèm 3 tab điều hướng qua Floating **`GlassTabBar`** (`src/app/navigation/AppNavigator.tsx`):

1. **Liquid Glass (`LiquidGlassScreen.tsx`)**: Trình diễn chuyển đổi 3 Skia Shaders thời gian thực, bật/tắt Liquid Glass Compose, Dark Mode, các biến thể `LiquidGlassButton`, 4 kiểu `WaterdropToast` và `LiquidGlassConfirmationModal` (dạng Bottom & Center).
2. **Design System (`DesignSystemScreen.tsx`)**: Kiểm thử trực tiếp 9 trọng lượng chữ `GoogleSansFlex120pt` qua ô nhập liệu tùy biến, bảng màu Light/Dark theo từng nhóm token, nút bấm chuẩn hóa (`Button`), `Skeleton` shimmer và `EmptyStateCard`.
3. **Modules (21) (`NativeModulesScreen.tsx`)**: Bảng chẩn đoán phần cứng trực tiếp (gọi `CustomDeviceInfo`, `CustomCrypto` SHA-256, `CustomNetInfo`, `CustomOrientation`, `CustomFS`) cùng danh mục tìm kiếm/lọc theo 5 nhóm cho toàn bộ 21 custom native modules.

---

## 🤖 Quy chuẩn Code & Tài liệu cho AI

Để giữ chất lượng mã nguồn đồng nhất khi phát triển thêm tính năng mới hoặc làm việc cùng AI Coding Assistant, vui lòng đọc [`CODEBASE_GUIDE.md`](CODEBASE_GUIDE.md). Các nguyên tắc bắt buộc gồm:

1. **Tuyệt đối không dùng `any`**: Khai báo rõ `interface` / `type`, dùng `unknown` khi cần thu hẹp kiểu lúc runtime.
2. **Chỉ dùng Path Alias (`@/` & `@modules/`)**: Không dùng `../../`.
3. **Bắt buộc dùng `Text` & `TextInput` tùy biến** từ `@/shared/components` và **không dùng `lineHeight`**.
4. **Dùng màu từ `useAppTheme()`**: Không hardcode mã màu trong màn hình để đảm bảo Light/Dark Mode hoạt động xuyên suốt.
5. **Kiểm tra sau khi sửa code:** Chạy `npm run typecheck` và `npm run lint` trước khi commit.
