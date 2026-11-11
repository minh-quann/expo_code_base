import { requireNativeModule } from 'expo-modules-core';
import { CropData, CropResult, CustomImageCropperNativeModule } from './types';

export * from './types';

let nativeModule: CustomImageCropperNativeModule | null = null;
try {
    nativeModule = requireNativeModule<CustomImageCropperNativeModule>('CustomImageCropper');
} catch (e) {
    console.warn('[CustomImageCropper] Failed to load native module:', e);
}

/**
 * Crop an image from URI based on pixel offset and size.
 *
 * @param uri Image URI (file://, content://, data:image/...)
 * @param cropData Crop dimensions and format options
 * @returns Promise resolving to CropResult with uri and dimensions
 */
export async function cropImage(uri: string, cropData: CropData): Promise<CropResult> {
    if (!nativeModule) {
        throw new Error('[CustomImageCropper] Native module is not available');
    }
    const croppedUri = await nativeModule.cropImage(uri, cropData);
    return {
        uri: croppedUri,
        size: {
            width: cropData.displaySize?.width ?? cropData.size.width,
            height: cropData.displaySize?.height ?? cropData.size.height,
        },
    };
}

const ImageEditor = {
    cropImage,
};

export default ImageEditor;
