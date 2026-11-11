import { NativeModule, requireNativeModule } from 'expo-modules-core';

declare class CustomSoundPlayerModuleType extends NativeModule {
    playSound(name: string, volume?: number): void;
    stopSound(name?: string): void;
    preloadSound(name: string): void;
}

const CustomSoundPlayerModule =
    requireNativeModule<CustomSoundPlayerModuleType>('CustomSoundPlayer');

export function playSound(name: string, volume: number = 0.8): void {
    CustomSoundPlayerModule?.playSound?.(name, volume);
}

export function stopSound(name?: string): void {
    CustomSoundPlayerModule?.stopSound?.(name);
}

export function preloadSound(name: string): void {
    CustomSoundPlayerModule?.preloadSound?.(name);
}

const CustomSoundPlayer = {
    playSound,
    stopSound,
    preloadSound,
};

export default CustomSoundPlayer;
