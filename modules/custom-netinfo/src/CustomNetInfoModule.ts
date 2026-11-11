import { NativeModule, requireNativeModule, EventEmitter } from 'expo-modules-core';
import { NetInfoState, NetInfoChangeHandler, NetInfoSubscription } from './types';

export type CustomNetInfoEvents = {
    onNetInfoChange: (state: NetInfoState) => void;
};

declare class CustomNetInfoNativeModule extends NativeModule<CustomNetInfoEvents> {
    getCurrentState(): Promise<NetInfoState>;
    startListening(): void;
    stopListening(): void;
}

let nativeModule: CustomNetInfoNativeModule | null = null;
try {
    nativeModule = requireNativeModule<CustomNetInfoNativeModule>('CustomNetInfo');
} catch (e) {
    console.warn('[CustomNetInfo] Failed to load native module:', e);
}

export const CustomNetInfoEmitter = nativeModule
    ? new EventEmitter<CustomNetInfoEvents>(nativeModule)
    : null;

let lastKnownState: NetInfoState = {
    type: 'unknown',
    isConnected: true,
    isInternetReachable: true,
    isWifiEnabled: false,
    details: null,
};

// Update lastKnownState on every change event
if (CustomNetInfoEmitter) {
    CustomNetInfoEmitter.addListener('onNetInfoChange', (state: NetInfoState) => {
        lastKnownState = state;
    });
}

/**
 * Fetch the current network connection state.
 */
export async function fetch(): Promise<NetInfoState> {
    if (nativeModule && typeof nativeModule.getCurrentState === 'function') {
        try {
            const state = await nativeModule.getCurrentState();
            lastKnownState = state;
            return state;
        } catch (_err) {
            return lastKnownState;
        }
    }
    return lastKnownState;
}

/**
 * Refresh current state and return it.
 */
export async function refresh(): Promise<NetInfoState> {
    return fetch();
}

/**
 * Subscribe to network state changes.
 * Returns an unsubscribe function with a `.remove()` method for compatibility.
 */
export function addEventListener(
    listener: NetInfoChangeHandler
): NetInfoSubscription & { remove: () => void } {
    let subscription: { remove: () => void } | null = null;

    if (CustomNetInfoEmitter) {
        subscription = CustomNetInfoEmitter.addListener(
            'onNetInfoChange',
            (state: NetInfoState) => {
                listener(state);
            }
        );
    }

    const unsubscribe = (() => {
        subscription?.remove();
    }) as NetInfoSubscription & { remove: () => void };

    unsubscribe.remove = () => {
        subscription?.remove();
    };

    return unsubscribe;
}

export const NetInfo = {
    fetch,
    refresh,
    addEventListener,
};

export default NetInfo;
