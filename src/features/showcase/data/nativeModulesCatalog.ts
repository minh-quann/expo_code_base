/**
 * @file nativeModulesCatalog.ts
 * @description Structured catalog metadata for all 21 extracted Expo custom native modules.
 */
import type {
    CategoryFilterOption,
    NativeModuleCatalogItem,
} from '@/features/showcase/types/showcase.types';

export const MODULE_CATEGORY_FILTERS: ReadonlyArray<CategoryFilterOption> = [
    { key: 'all', label: 'All (21)' },
    { key: 'media', label: 'Media & Audio' },
    { key: 'files', label: 'Files & PDF' },
    { key: 'network', label: 'Net & Sync' },
    { key: 'hardware', label: 'Hardware & BLE' },
    { key: 'ui', label: 'Native UI & ML' },
];

export const NATIVE_MODULES_CATALOG: ReadonlyArray<NativeModuleCatalogItem> = [
    {
        id: 'custom-camera-stream',
        name: 'CustomCameraStream',
        directory: 'modules/custom-camera-stream',
        category: 'media',
        platforms: ['Android', 'iOS'],
        nativeEngine: 'WebRTC shared EglBase, Grace Period 5000ms, Metal/AVCapture',
        summary:
            'Hardware-accelerated live camera & WebRTC video stream view eliminating surface flicker across screen transitions.',
        keyApis: ['CustomCameraStreamView', 'startStream', 'stopStream', 'switchCamera'],
    },
    {
        id: 'custom-dav-converter',
        name: 'CustomDavConverter',
        directory: 'modules/custom-dav-converter',
        category: 'media',
        platforms: ['Android', 'iOS'],
        nativeEngine: 'Binary DHAV Parser + MediaCodec/MediaMuxer (H.264/HEVC)',
        summary:
            'Parses binary camera DAV streams, extracts Annex-B VPS/SPS/PPS frames, and remuxes directly into MP4.',
        keyApis: ['convertDavToMp4', 'cancelConversion'],
    },
    {
        id: 'custom-pcm-player',
        name: 'CustomPcmPlayer',
        directory: 'modules/custom-pcm-player',
        category: 'media',
        platforms: ['Android', 'iOS'],
        nativeEngine: 'AudioTrack / AudioRecord + AVAudioEngine AEC',
        summary:
            'Full-duplex low-latency PCM audio streaming & capture with hardware AcousticEchoCanceler and transient preservation.',
        keyApis: ['startPlayer', 'feedPcm', 'startRecording', 'stopRecording'],
    },
    {
        id: 'custom-sound-player',
        name: 'CustomSoundPlayer',
        directory: 'modules/custom-sound-player',
        category: 'media',
        platforms: ['Android', 'iOS'],
        nativeEngine: 'MediaPlayer / SoundPool / AVAudioPlayer',
        summary:
            'Zero-bloat native UI & notification sound cue playback without bundled media player overhead.',
        keyApis: ['playSound', 'stop', 'setVolume'],
    },
    {
        id: 'custom-image-cropper',
        name: 'CustomImageCropper',
        directory: 'modules/custom-image-cropper',
        category: 'media',
        platforms: ['Android', 'iOS'],
        nativeEngine: 'BitmapRegionDecoder + EXIF Orientation + UIImage CI/CG',
        summary:
            'Memory-safe high-resolution image cropper with automatic EXIF rotation normalization and JPEG/PNG output.',
        keyApis: ['cropImage', 'CropData', 'CropResult'],
    },
    {
        id: 'custom-background-remover',
        name: 'CustomBackgroundRemover',
        directory: 'modules/custom-background-remover',
        category: 'ui',
        platforms: ['Android', 'iOS'],
        nativeEngine: 'Google ML Kit Subject Segmentation & Vision VNGenerateForegroundInstanceMaskRequest',
        summary:
            'On-device subject segmentation and background removal with optional transparent bounding-box trimming.',
        keyApis: ['isSupported', 'removeBackground'],
    },
    {
        id: 'custom-qr-code',
        name: 'CustomQRCode',
        directory: 'modules/custom-qr-code',
        category: 'ui',
        platforms: ['Android', 'iOS'],
        nativeEngine: 'ZXing Core + CoreImage CIQRCodeGenerator',
        summary:
            'High-DPI QR code native view and headless generator with embedded rounded center logo, Base64, and file export.',
        keyApis: ['CustomQRCodeView', 'CustomQRCode.generateBase64', 'CustomQRCode.saveToFile'],
    },
    {
        id: 'custom-tile-renderer',
        name: 'CustomTileRenderer',
        directory: 'modules/custom-tile-renderer',
        category: 'ui',
        platforms: ['Android', 'iOS'],
        nativeEngine: 'Embedded 127.0.0.1 ServerSocket (4 threads) + 40MB LruCache + Canvas Rasterizer',
        summary:
            'Offline GIS map tile server rasterizing GeoJSON polygons on demand into 256x256 Slippy PNG tiles.',
        keyApis: ['startServer', 'stopServer', 'loadGeoJsonZones', 'clearCache'],
    },
    {
        id: 'native-wheel-picker',
        name: 'NativeWheelPicker',
        directory: 'modules/native-wheel-picker',
        category: 'ui',
        platforms: ['Android', 'iOS'],
        nativeEngine: 'Android NumberPicker / UIKit UIPickerView',
        summary:
            'Platform-native physics wheel selector exposed cleanly via Expo Modules ViewManager.',
        keyApis: ['NativeWheelPickerView', 'onValueChange'],
    },
    {
        id: 'custom-fs',
        name: 'CustomFS',
        directory: 'modules/custom-fs',
        category: 'files',
        platforms: ['Android', 'iOS'],
        nativeEngine: 'java.io / OkHttp / NSFileManager + URLSession',
        summary:
            'Drop-in native file system replacement supporting read/write, stat, directory traversal, media scan, and tracked downloads.',
        keyApis: ['DocumentDirectoryPath', 'readFile', 'writeFile', 'downloadFile', 'stopDownload'],
    },
    {
        id: 'custom-document-picker',
        name: 'CustomDocumentPicker',
        directory: 'modules/custom-document-picker',
        category: 'files',
        platforms: ['Android', 'iOS'],
        nativeEngine: 'Storage Access Framework (SAF) + UIDocumentPickerViewController',
        summary:
            'System document picker with MIME normalization and automatic local cache copy for reliable file reads.',
        keyApis: ['pick', 'pickSingle', 'types', 'isCancel'],
    },
    {
        id: 'custom-file-viewer',
        name: 'CustomFileViewer',
        directory: 'modules/custom-file-viewer',
        category: 'files',
        platforms: ['Android', 'iOS'],
        nativeEngine: 'FileProvider Intent Chooser + QLPreviewController',
        summary:
            'Opens PDFs, spreadsheets, documents, and media in system viewers with scoped URI permissions.',
        keyApis: ['open', 'CustomFileViewerOptions'],
    },
    {
        id: 'custom-inline-pdf',
        name: 'CustomInlinePdf',
        directory: 'modules/custom-inline-pdf',
        category: 'files',
        platforms: ['Android', 'iOS'],
        nativeEngine: 'Android PdfRenderer + Apple PDFKit PDFView',
        summary:
            'Embedded zero-dependency inline PDF reader view with native page zoom, scroll, and page-change events.',
        keyApis: ['CustomInlinePdf', 'onLoadComplete', 'onPageChanged'],
    },
    {
        id: 'custom-sse-client',
        name: 'CustomSseClient',
        directory: 'modules/custom-sse-client',
        category: 'network',
        platforms: ['Android', 'iOS'],
        nativeEngine: 'OkHttp EventSource (readTimeout=0) + URLSession Stream',
        summary:
            'Spec-compliant Server-Sent Events (SSE) client with unlimited long-polling read timeouts and automatic reconnect backoff.',
        keyApis: ['EventSource', 'addEventListener', 'close'],
    },
    {
        id: 'custom-netinfo',
        name: 'CustomNetInfo',
        directory: 'modules/custom-netinfo',
        category: 'network',
        platforms: ['Android', 'iOS'],
        nativeEngine: 'ConnectivityManager NetworkCallback + NWPathMonitor',
        summary:
            'Reactive network status & transport monitor with React hook integration (`useNetInfo`).',
        keyApis: ['fetch', 'refresh', 'addEventListener', 'useNetInfo'],
    },
    {
        id: 'custom-crypto',
        name: 'CustomCrypto',
        directory: 'modules/custom-crypto',
        category: 'network',
        platforms: ['Android', 'iOS'],
        nativeEngine: 'javax.crypto Mac/MessageDigest + Apple CommonCrypto',
        summary:
            'Synchronous cryptographic primitives for request signing (HMAC-SHA256 Base64) and content hashing (SHA-256 hex).',
        keyApis: ['hmacSha256', 'sha256'],
    },
    {
        id: 'custom-app-update',
        name: 'CustomAppUpdate',
        directory: 'modules/custom-app-update',
        category: 'network',
        platforms: ['Android', 'iOS'],
        nativeEngine: 'Google Play AppUpdateManager + iTunes Lookup API',
        summary:
            'Native Play Store Immediate/Flexible in-app update flows on Android and App Store version lookup on iOS.',
        keyApis: ['checkUpdate', 'startUpdate'],
    },
    {
        id: 'scale-ble',
        name: 'ScaleBleModule',
        directory: 'modules/scale-ble',
        category: 'hardware',
        platforms: ['Android', 'iOS'],
        nativeEngine: 'BluetoothLeScanner / GATT + CoreBluetooth CBCentralManager (NUS 6E40)',
        summary:
            'Nordic UART Service (NUS) BLE serial weight & telemetry bridge with buffered JSON packet framing.',
        keyApis: ['startScan', 'connect', 'sendControlCommand', 'setKeepScreenOn'],
    },
    {
        id: 'custom-device-info',
        name: 'CustomDeviceInfo',
        directory: 'modules/custom-device-info',
        category: 'hardware',
        platforms: ['Android', 'iOS'],
        nativeEngine: 'PackageManager / Build / ActivityManager + UIDevice / ProcessInfo',
        summary:
            'Fast synchronous & async device telemetry: app version, build number, RAM capacity, emulator check, and hardware ID.',
        keyApis: ['getVersion', 'getModel', 'getTotalMemory', 'getUniqueId', 'isEmulator'],
    },
    {
        id: 'custom-orientation',
        name: 'CustomOrientation',
        directory: 'modules/custom-orientation',
        category: 'hardware',
        platforms: ['Android', 'iOS'],
        nativeEngine: 'Activity.requestedOrientation + UIWindowScene.requestGeometryUpdate',
        summary:
            'Programmatic portrait/landscape orientation locking and live accelerometer orientation listener.',
        keyApis: ['lockToPortrait', 'lockToLandscape', 'unlockAllOrientations', 'getOrientation'],
    },
    {
        id: 'custom-shake',
        name: 'CustomShake',
        directory: 'modules/custom-shake',
        category: 'hardware',
        platforms: ['Android', 'iOS'],
        nativeEngine: 'SensorManager Linear Acceleration + UIEvent.EventSubtype.motionShake',
        summary:
            'Low-overhead hardware shake gesture detector useful for developer menus, diagnostics, or feedback triggers.',
        keyApis: ['addListener', 'removeAllListeners'],
    },
];
