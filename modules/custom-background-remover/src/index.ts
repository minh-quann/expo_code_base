import { requireNativeModule } from 'expo-modules-core';

export interface BackgroundRemoverOptions {
    /**
     * Whether to crop tightly to the subject bounding box, trimming transparent margins.
     * Defaults to true.
     */
    trimPadding?: boolean;
}

interface CustomBackgroundRemoverNativeModule {
    isSupported: () => Promise<boolean>;
    removeBackground: (imageUri: string, options?: BackgroundRemoverOptions) => Promise<string>;
}

let nativeModule: CustomBackgroundRemoverNativeModule | null = null;
try {
    nativeModule =
        requireNativeModule<CustomBackgroundRemoverNativeModule>('CustomBackgroundRemover');
} catch (e) {
    console.warn('[CustomBackgroundRemover] Failed to load native module:', e);
}

/**
 * Check if the current device/OS supports on-device background removal.
 */
export async function isBackgroundRemovalSupported(): Promise<boolean> {
    if (!nativeModule?.isSupported) return false;
    try {
        return await nativeModule.isSupported();
    } catch {
        return false;
    }
}

/**
 * Map native background removal errors to user-friendly Vietnamese messages.
 */
export function getBackgroundRemovalErrorMessage(error: unknown): string {
    if (!error) {
        return 'Không thể tách nền cho bức ảnh này, vui lòng thử lại.';
    }

    const err = error as { code?: string; message?: string };
    const code = (err.code || '').toUpperCase();
    const message = (err.message || '').toLowerCase();

    // 1. Cannot detect foreground subject
    if (
        code.includes('NO_FOREGROUND') ||
        message.includes('err_no_foreground') ||
        message.includes('no foreground') ||
        message.includes('undefined reason') ||
        message.includes('không nhận diện được chủ thể')
    ) {
        return 'Không nhận diện được phương tiện hoặc chủ thể rõ ràng trong ảnh để tách nền. Vui lòng chọn ảnh chụp rõ nét hơn.';
    }

    // 2. Failed to load image from URI
    if (
        code.includes('LOAD_IMAGE') ||
        message.includes('err_load_image') ||
        message.includes('load image') ||
        message.includes('load bitmap')
    ) {
        return 'Không thể đọc file ảnh này. Vui lòng thử chọn lại ảnh khác.';
    }

    // 3. Invalid image data
    if (code.includes('INVALID_IMAGE') || message.includes('invalid_image')) {
        return 'Định dạng ảnh không hợp lệ hoặc file ảnh bị lỗi. Vui lòng chọn ảnh khác.';
    }

    // 4. OS version not supported (requires iOS 17+)
    if (
        code.includes('UNSUPPORTED_OS') ||
        message.includes('unsupported_os') ||
        message.includes('ios 17')
    ) {
        return 'Thiết bị yêu cầu hệ điều hành iOS 17 trở lên để sử dụng tính năng tách nền tự động.';
    }

    // 5. Simulator unsupported
    if (code.includes('SIMULATOR') || message.includes('simulator')) {
        return 'Tính năng tách nền không hỗ trợ trên máy ảo (Simulator). Vui lòng thử trên thiết bị thật.';
    }

    // 6. Vision / segmentation failed
    if (
        code.includes('VISION_FAILED') ||
        code.includes('SEGMENTATION_FAILED') ||
        code.includes('PROCESSING') ||
        message.includes('segmentation') ||
        message.includes('vision')
    ) {
        return 'Quá trình tách nền gặp sự cố do góc chụp hoặc ánh sáng. Vui lòng thử lại với ảnh khác.';
    }

    // 7. Output image save / encode failure
    if (
        code.includes('SAVE_IMAGE') ||
        code.includes('PNG_ENCODE') ||
        code.includes('CONVERT') ||
        message.includes('png')
    ) {
        return 'Không thể xuất file ảnh sau khi tách nền. Vui lòng thử lại.';
    }

    // 8. Native module not available
    if (message.includes('native module is not available')) {
        return 'Tính năng tách nền chưa sẵn sàng trên thiết bị này.';
    }

    return 'Không thể tách nền cho bức ảnh này. Vui lòng thử lại hoặc chọn ảnh khác.';
}

/**
 * Remove background from an image on-device using ML Kit (Android) or Apple Vision (iOS 17+).
 * Returns the file URI (`file://...`) of a newly saved transparent PNG in cache.
 */
export async function removeBackground(
    imageUri: string,
    options: BackgroundRemoverOptions = { trimPadding: true }
): Promise<string> {
    if (!nativeModule?.removeBackground) {
        throw new Error('Tính năng tách nền chưa sẵn sàng trên thiết bị này.');
    }
    try {
        return await nativeModule.removeBackground(imageUri, options);
    } catch (error: unknown) {
        const viMessage = getBackgroundRemovalErrorMessage(error);
        const enhancedError = new Error(viMessage);
        (enhancedError as unknown as { originalError: unknown }).originalError = error;
        throw enhancedError;
    }
}

const BackgroundRemover = {
    isSupported: isBackgroundRemovalSupported,
    removeBackground,
    getErrorMessage: getBackgroundRemovalErrorMessage,
};

export default BackgroundRemover;
