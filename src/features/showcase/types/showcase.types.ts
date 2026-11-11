/**
 * @file showcase.types.ts
 * @description Strict TypeScript definitions for the showcase screens, module catalog, and diagnostics.
 */

export type ModuleCategory = 'all' | 'media' | 'network' | 'hardware' | 'files' | 'ui';

export interface NativeModuleCatalogItem {
    id: string;
    name: string;
    directory: string;
    category: Exclude<ModuleCategory, 'all'>;
    platforms: ReadonlyArray<'Android' | 'iOS'>;
    nativeEngine: string;
    summary: string;
    keyApis: ReadonlyArray<string>;
}

export interface CategoryFilterOption {
    key: ModuleCategory;
    label: string;
}

export interface DeviceTelemetrySnapshot {
    version: string;
    buildNumber: string;
    bundleId: string;
    brand: string;
    model: string;
    systemName: string;
    systemVersion: string;
    totalMemoryMb: number;
    isEmulator: boolean;
    uniqueId: string;
}

export interface NetworkSnapshot {
    type: string;
    isConnected: boolean | null;
    isInternetReachable: boolean | null;
    isWifiEnabled?: boolean;
}

export interface ColorSwatchItem {
    label: string;
    hex: string;
}

export interface ColorPaletteGroup {
    title: string;
    swatches: ReadonlyArray<ColorSwatchItem>;
}

export interface FontWeightSample {
    weightLabel: string;
    weightValue: '100' | '200' | '300' | '400' | '500' | '600' | '700' | '800' | '900';
    familyName: string;
}
