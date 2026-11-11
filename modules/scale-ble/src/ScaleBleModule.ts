import { NativeModule, requireNativeModule, EventEmitter } from 'expo-modules-core';
import { EScaleControlCommand } from './ScaleBle.types';

declare class ScaleBleModuleType extends NativeModule {
    isBluetoothEnabled(): boolean;
    requestEnableBluetooth(): void;
    checkPermissions(): boolean;
    requestPermissions(): Promise<boolean>;
    startScan(): void;
    stopScan(): void;
    connect(deviceAddress: string): void;
    connectViaScan(deviceAddress: string): void;
    disconnect(): void;
    sendControlCommand(command: EScaleControlCommand): void;
    setKeepScreenOn(enabled: boolean): void;
}

const ScaleBleModule = requireNativeModule<ScaleBleModuleType>('ScaleBleModule');

export const ScaleBleEmitter = new EventEmitter(ScaleBleModule);

export default ScaleBleModule;
