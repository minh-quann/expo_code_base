import { requireNativeModule } from 'expo-modules-core';

interface CustomDeviceInfoNativeModule {
    version?: string;
    buildNumber?: string;
    bundleId?: string;
    brand?: string;
    model?: string;
    uniqueId?: string;
    totalMemory?: number;
    systemVersion?: string;
    systemName?: string;
    installerPackageName?: string;
    isEmulator?: boolean | (() => Promise<boolean> | boolean);

    getVersion?: () => string;
    getBuildNumber?: () => string;
    getBundleId?: () => string;
    getBrand?: () => string;
    getModel?: () => string;
    getUniqueId?: () => Promise<string> | string;
    getUniqueIdSync?: () => string;
    getTotalMemory?: () => Promise<number> | number;
    getTotalMemorySync?: () => number;
    getInstallerPackageName?: () => Promise<string> | string;
    getSystemVersion?: () => string;
    getSystemName?: () => string;
}

let nativeModule: CustomDeviceInfoNativeModule | null = null;
try {
    nativeModule = requireNativeModule<CustomDeviceInfoNativeModule>('CustomDeviceInfo');
} catch (e) {
    console.warn('[CustomDeviceInfo] Failed to load native module:', e);
}

export function getVersion(): string {
    if (typeof nativeModule?.getVersion === 'function') {
        return nativeModule.getVersion();
    }
    return nativeModule?.version ?? '1.0.0';
}

export function getBuildNumber(): string {
    if (typeof nativeModule?.getBuildNumber === 'function') {
        return nativeModule.getBuildNumber();
    }
    return nativeModule?.buildNumber ?? '1';
}

export function getBundleId(): string {
    if (typeof nativeModule?.getBundleId === 'function') {
        return nativeModule.getBundleId();
    }
    return nativeModule?.bundleId ?? '';
}

export function getBrand(): string {
    if (typeof nativeModule?.getBrand === 'function') {
        return nativeModule.getBrand();
    }
    return nativeModule?.brand ?? 'unknown';
}

export function getModel(): string {
    if (typeof nativeModule?.getModel === 'function') {
        return nativeModule.getModel();
    }
    return nativeModule?.model ?? 'unknown';
}

export async function getUniqueId(): Promise<string> {
    if (typeof nativeModule?.getUniqueId === 'function') {
        return await nativeModule.getUniqueId();
    }
    if (typeof nativeModule?.getUniqueIdSync === 'function') {
        return nativeModule.getUniqueIdSync();
    }
    return nativeModule?.uniqueId ?? 'unknown';
}

export function getUniqueIdSync(): string {
    if (typeof nativeModule?.getUniqueIdSync === 'function') {
        return nativeModule.getUniqueIdSync();
    }
    return nativeModule?.uniqueId ?? 'unknown';
}

export async function getTotalMemory(): Promise<number> {
    if (typeof nativeModule?.getTotalMemory === 'function') {
        return await nativeModule.getTotalMemory();
    }
    if (typeof nativeModule?.getTotalMemorySync === 'function') {
        return nativeModule.getTotalMemorySync();
    }
    return nativeModule?.totalMemory ?? 0;
}

export function getTotalMemorySync(): number {
    if (typeof nativeModule?.getTotalMemorySync === 'function') {
        return nativeModule.getTotalMemorySync();
    }
    return nativeModule?.totalMemory ?? 0;
}

export async function getInstallerPackageName(): Promise<string> {
    if (typeof nativeModule?.getInstallerPackageName === 'function') {
        return await nativeModule.getInstallerPackageName();
    }
    return nativeModule?.installerPackageName ?? '';
}

export function getSystemVersion(): string {
    if (typeof nativeModule?.getSystemVersion === 'function') {
        return nativeModule.getSystemVersion();
    }
    return nativeModule?.systemVersion ?? '';
}

export function getSystemName(): string {
    if (typeof nativeModule?.getSystemName === 'function') {
        return nativeModule.getSystemName();
    }
    return nativeModule?.systemName ?? '';
}

export async function isEmulator(): Promise<boolean> {
    if (typeof nativeModule?.isEmulator === 'function') {
        return await nativeModule.isEmulator();
    }
    if (typeof nativeModule?.isEmulator === 'boolean') {
        return nativeModule.isEmulator;
    }
    return false;
}

export function isEmulatorSync(): boolean {
    if (typeof nativeModule?.isEmulator === 'boolean') {
        return nativeModule.isEmulator;
    }
    return false;
}

const DeviceInfo = {
    getVersion,
    getBuildNumber,
    getBundleId,
    getBrand,
    getModel,
    getUniqueId,
    getUniqueIdSync,
    getTotalMemory,
    getTotalMemorySync,
    getInstallerPackageName,
    getSystemVersion,
    getSystemName,
    isEmulator,
    isEmulatorSync,
};

export default DeviceInfo;
