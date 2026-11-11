import {
    NativeModule,
    requireNativeModule,
    EventEmitter,
    NativeModulesProxy,
} from 'expo-modules-core';

declare class CustomPcmPlayerModuleType extends NativeModule {
    startPlayer(sampleRate: number, sessionId?: number | null): void;
    writeChunk(base64Data: string): void;
    stopPlayer(): void;
    clearPlayer(): void;

    startRecording(sampleRate: number, channels: number, bitsPerChannel: number): void;
    stopRecording(): void;
    requestPermission(): Promise<boolean>;
    checkPermission(): boolean;
}

const CustomPcmPlayer = requireNativeModule<CustomPcmPlayerModuleType>('CustomPcmPlayer');

export const CustomAudioEmitter = new EventEmitter(
    CustomPcmPlayer ?? NativeModulesProxy.CustomPcmPlayer
);
export default CustomPcmPlayer;
