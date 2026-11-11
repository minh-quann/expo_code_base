import {
    NativeModule,
    requireNativeModule,
    EventEmitter,
    EventSubscription,
} from 'expo-modules-core';

export type CustomShakeEvents = {
    onShake: () => void;
};

declare class CustomShakeModuleType extends NativeModule<CustomShakeEvents> {
    startListening(): void;
    stopListening(): void;
    setThreshold(threshold: number): void;
}

const CustomShakeModule = requireNativeModule<CustomShakeModuleType>('CustomShake');

export const CustomShakeEmitter = new EventEmitter<CustomShakeEvents>(CustomShakeModule);

/**
 * Register a listener for shake events.
 * Returns an EventSubscription object with a .remove() method.
 */
export function addListener(listener: () => void): EventSubscription {
    return CustomShakeEmitter.addListener('onShake', listener);
}

export function startListening(): void {
    CustomShakeModule?.startListening?.();
}

export function stopListening(): void {
    CustomShakeModule?.stopListening?.();
}

export function setThreshold(threshold: number): void {
    CustomShakeModule?.setThreshold?.(threshold);
}

const CustomShake = {
    addListener,
    addShakeListener: addListener,
    startListening,
    stopListening,
    setThreshold,
};

export default CustomShake;
