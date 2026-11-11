import { NativeModule, requireNativeModule, EventEmitter } from 'expo-modules-core';
import { CustomSseClientNativeEvents } from './CustomSseClient.types';

declare class CustomSseClientNativeModule extends NativeModule<CustomSseClientNativeEvents> {
    connect(
        id: string,
        url: string,
        options?: {
            method?: string;
            headers?: Record<string, string>;
            body?: string;
        }
    ): void;
    close(id: string): void;
    closeAll(): void;
}

const CustomSseClientModule = requireNativeModule<CustomSseClientNativeModule>('CustomSseClient');

export const CustomSseEmitter = new EventEmitter<CustomSseClientNativeEvents>(
    CustomSseClientModule
);

export default CustomSseClientModule;
