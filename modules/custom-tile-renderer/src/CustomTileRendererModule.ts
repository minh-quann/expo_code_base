import { requireNativeModule } from 'expo-modules-core';

export interface TileServerInfo {
    port: number;
    baseUrl: string;
}

export interface SetLayerResult {
    layerId: string;
    count: number;
    urlTemplate: string;
}

export interface InputPolygon {
    id: string;
    coordinates: { latitude: number; longitude: number }[];
    holes?: { latitude: number; longitude: number }[][];
    fillColor: string;
    strokeColor: string;
    strokeWidth?: number;
    properties?: Record<string, unknown>;
}

export interface FoundFeature {
    id: string;
    properties: Record<string, unknown>;
    coordinates: { latitude: number; longitude: number }[];
    holes?: { latitude: number; longitude: number }[][];
}

interface CustomTileRendererNativeModule {
    startServer?: () => TileServerInfo;
    stopServer?: () => boolean;
    getTileUrlTemplate?: (layerId: string) => string;
    setLayerPolygons?: (layerId: string, polygons: InputPolygon[]) => Promise<SetLayerResult>;
    findFeatureAt?: (layerId: string, lat: number, lng: number) => FoundFeature | null;
    clearLayer?: (layerId: string) => boolean;
}

let nativeModule: CustomTileRendererNativeModule | null = null;
try {
    nativeModule = requireNativeModule<CustomTileRendererNativeModule>('CustomTileRenderer');
} catch (e) {
    console.warn('[CustomTileRenderer] Native module not loaded (requires native rebuild):', e);
}

export function isTileRendererAvailable(): boolean {
    return nativeModule !== null && typeof nativeModule.setLayerPolygons === 'function';
}

export function startTileServer(): TileServerInfo | null {
    if (!nativeModule?.startServer) return null;
    return nativeModule.startServer();
}

export function stopTileServer(): boolean {
    if (!nativeModule?.stopServer) return false;
    return nativeModule.stopServer();
}

export function getTileUrlTemplate(layerId: string): string | null {
    if (!nativeModule?.getTileUrlTemplate) return null;
    return nativeModule.getTileUrlTemplate(layerId);
}

export async function setLayerPolygons(
    layerId: string,
    polygons: InputPolygon[]
): Promise<SetLayerResult | null> {
    if (!nativeModule?.setLayerPolygons) return null;
    return await nativeModule.setLayerPolygons(layerId, polygons);
}

export function findFeatureAt(layerId: string, lat: number, lng: number): FoundFeature | null {
    if (!nativeModule?.findFeatureAt) return null;
    return nativeModule.findFeatureAt(layerId, lat, lng);
}

export function clearLayerTiles(layerId: string): boolean {
    if (!nativeModule?.clearLayer) return false;
    return nativeModule.clearLayer(layerId);
}
