import { NativeModule, requireNativeModule } from 'expo-modules-core';
import { DavConvertResult, DavConvertOptions } from './types';

declare class CustomDavConverterNativeModule extends NativeModule {
    convertDavToMp4(inputPath: string, options?: DavConvertOptions): Promise<DavConvertResult>;
    isDavFile(filePath: string): Promise<boolean>;
    clearCache(): Promise<boolean>;
    getCacheSize(): Promise<number>;
}

let nativeModule: CustomDavConverterNativeModule | null = null;
try {
    nativeModule = requireNativeModule<CustomDavConverterNativeModule>('CustomDavConverter');
} catch (e) {
    console.warn('[CustomDavConverter] Failed to load native module:', e);
}

/**
 * Remux a Dahua .dav file to a standard .mp4 video file.
 *
 * @param inputPath Local file path (`file://...` or `/path/...`) or remote HTTP/HTTPS URL
 * @param options Optional output path, target FPS, and expected duration in seconds
 * @returns Convert result with output MP4 path
 */
export async function convertDavToMp4(
    inputPath: string,
    options?: DavConvertOptions
): Promise<DavConvertResult> {
    if (!nativeModule?.convertDavToMp4) {
        return {
            success: false,
            outputPath: '',
            error: 'CustomDavConverter native module is not available',
        };
    }
    return nativeModule.convertDavToMp4(inputPath, options ?? {});
}

/**
 * Check whether a given file is a Dahua .dav video file.
 */
export async function isDavFile(filePath: string): Promise<boolean> {
    if (!nativeModule?.isDavFile) {
        return filePath.toLowerCase().endsWith('.dav');
    }
    return nativeModule.isDavFile(filePath);
}

/**
 * Proactively clear all cached converted MP4 and temp DAV files from disk.
 */
export async function clearCache(): Promise<boolean> {
    if (!nativeModule?.clearCache) {
        return false;
    }
    return nativeModule.clearCache();
}

/**
 * Get total byte size of all cached videos on disk.
 */
export async function getCacheSize(): Promise<number> {
    if (!nativeModule?.getCacheSize) {
        return 0;
    }
    return nativeModule.getCacheSize();
}

export const DavConverter = {
    convertDavToMp4,
    isDavFile,
    clearCache,
    getCacheSize,
};

export default DavConverter;
