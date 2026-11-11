import { requireNativeModule } from 'expo-modules-core';
import { Platform, Linking } from 'react-native';

export interface AppUpdateCheckResult {
    shouldUpdate: boolean;
    isAvailable?: boolean;
    inProgress?: boolean;
    isImmediateAllowed?: boolean;
    isFlexibleAllowed?: boolean;
    availableVersionCode?: number;
    updatePriority?: number;
    clientVersionStalenessDays?: number;
    storeVersion?: string;
    storeUrl?: string;
    releaseNotes?: string;
}

export interface AppStoreLookupResult {
    version: string;
    storeUrl: string;
    releaseNotes: string;
}

interface CustomAppUpdateNativeModule {
    checkNeedsUpdate?: () => Promise<AppUpdateCheckResult>;
    startImmediateUpdate?: () => Promise<string>;
    startFlexibleUpdate?: () => Promise<string>;
    completeFlexibleUpdate?: () => Promise<boolean>;
    checkAppStoreVersion?: (bundleId: string, country: string) => Promise<AppStoreLookupResult>;
    openStoreUrl?: (url: string) => void;
}

let nativeModule: CustomAppUpdateNativeModule | null = null;
try {
    nativeModule = requireNativeModule<CustomAppUpdateNativeModule>('CustomAppUpdate');
} catch (e) {
    console.warn('[CustomAppUpdate] Failed to load native module:', e);
}

/**
 * Checks if a newer version is available on Google Play (Android only).
 */
export async function checkNeedsUpdate(): Promise<AppUpdateCheckResult> {
    if (Platform.OS === 'android') {
        if (!nativeModule?.checkNeedsUpdate) {
            throw new Error('CustomAppUpdate native module not available on Android');
        }
        return await nativeModule.checkNeedsUpdate();
    }
    return { shouldUpdate: false };
}

/**
 * Launches the official Google Play In-App Update immediate fullscreen sheet.
 */
export async function startImmediateUpdate(): Promise<string> {
    if (Platform.OS === 'android') {
        if (!nativeModule?.startImmediateUpdate) {
            throw new Error('CustomAppUpdate native module not available on Android');
        }
        return await nativeModule.startImmediateUpdate();
    }
    return 'NOT_SUPPORTED';
}

/**
 * Launches Google Play flexible background update sheet.
 */
export async function startFlexibleUpdate(): Promise<string> {
    if (Platform.OS === 'android') {
        if (!nativeModule?.startFlexibleUpdate) {
            throw new Error('CustomAppUpdate native module not available on Android');
        }
        return await nativeModule.startFlexibleUpdate();
    }
    return 'NOT_SUPPORTED';
}

/**
 * Completes and installs a downloaded flexible update.
 */
export async function completeFlexibleUpdate(): Promise<boolean> {
    if (Platform.OS === 'android' && typeof nativeModule?.completeFlexibleUpdate === 'function') {
        return await nativeModule.completeFlexibleUpdate();
    }
    return false;
}

/**
 * Look up official version on the Apple App Store with native or network fallback.
 */
export async function checkAppStoreVersion(
    bundleId: string,
    country = 'vn'
): Promise<AppStoreLookupResult> {
    if (Platform.OS === 'ios' && typeof nativeModule?.checkAppStoreVersion === 'function') {
        try {
            return await nativeModule.checkAppStoreVersion(bundleId, country);
        } catch (err) {
            console.warn(
                '[CustomAppUpdate] Native checkAppStoreVersion failed, falling back to fetch:',
                err
            );
        }
    }

    // Universal network fetch fallback
    try {
        const url = `https://itunes.apple.com/lookup?bundleId=${bundleId}&country=${country}&_=${Date.now()}`;
        const res = await fetch(url);
        const data = await res.json();
        const first = data?.results?.[0];
        return {
            version: first?.version || '0.0.0',
            storeUrl: first?.trackViewUrl || 'https://apps.apple.com/app/id6757392489',
            releaseNotes: first?.releaseNotes || '',
        };
    } catch {
        return {
            version: '0.0.0',
            storeUrl: 'https://apps.apple.com/app/id6757392489',
            releaseNotes: '',
        };
    }
}

/**
 * Opens Store or TestFlight URL safely with native handling.
 */
export function openStoreUrl(url: string): void {
    if (!url) return;
    let targetUrl = url;
    if (Platform.OS === 'ios' && targetUrl.includes('testflight.apple.com')) {
        targetUrl = targetUrl.replace(/^https?:\/\//, 'itms-beta://');
    }

    if (typeof nativeModule?.openStoreUrl === 'function') {
        nativeModule.openStoreUrl(targetUrl);
    } else {
        Linking.openURL(targetUrl).catch(err =>
            console.error('[CustomAppUpdate] Failed to open URL:', err)
        );
    }
}

const CustomAppUpdate = {
    checkNeedsUpdate,
    startImmediateUpdate,
    startFlexibleUpdate,
    completeFlexibleUpdate,
    checkAppStoreVersion,
    openStoreUrl,
};

export default CustomAppUpdate;
