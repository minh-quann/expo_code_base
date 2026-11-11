import {
    NativeModule,
    requireNativeModule,
    EventEmitter,
    EventSubscription,
} from 'expo-modules-core';
import { OrientationType, OrientationListener, OrientationSubscription } from './types';

export type CustomOrientationEvents = {
    onOrientationChange: (event: { orientation: OrientationType }) => void;
};

declare class CustomOrientationNativeModule extends NativeModule<CustomOrientationEvents> {
    lockToPortrait(): void;
    lockToLandscape(): void;
    lockToLandscapeLeft(): void;
    lockToLandscapeRight(): void;
    unlockAllOrientations(): void;
    getOrientation(): OrientationType;
}

let nativeModule: CustomOrientationNativeModule | null = null;
try {
    nativeModule = requireNativeModule<CustomOrientationNativeModule>('CustomOrientation');
} catch (e) {
    console.warn('[CustomOrientation] Failed to load native module:', e);
}

export const CustomOrientationEmitter = nativeModule
    ? new EventEmitter<CustomOrientationEvents>(nativeModule)
    : null;

const listenerMap = new Map<OrientationListener, EventSubscription>();

/**
 * Lock device screen orientation to Portrait.
 */
export function lockToPortrait(): void {
    nativeModule?.lockToPortrait?.();
}

/**
 * Lock device screen orientation to Landscape (sensor auto-rotates between left & right).
 */
export function lockToLandscape(): void {
    nativeModule?.lockToLandscape?.();
}

/**
 * Lock device screen orientation specifically to Landscape Left.
 */
export function lockToLandscapeLeft(): void {
    nativeModule?.lockToLandscapeLeft?.();
}

/**
 * Lock device screen orientation specifically to Landscape Right.
 */
export function lockToLandscapeRight(): void {
    nativeModule?.lockToLandscapeRight?.();
}

/**
 * Unlock all orientations.
 */
export function unlockAllOrientations(): void {
    nativeModule?.unlockAllOrientations?.();
}

/**
 * Get the current orientation synchronously or via callback.
 */
export function getOrientation(callback?: (orientation: OrientationType) => void): OrientationType {
    const current = nativeModule?.getOrientation?.() || 'PORTRAIT';
    if (typeof callback === 'function') {
        callback(current);
    }
    return current;
}

/**
 * Get initial orientation synchronously.
 */
export function getInitialOrientation(): OrientationType {
    return getOrientation();
}

/**
 * Add orientation change listener.
 */
export function addOrientationListener(listener: OrientationListener): OrientationSubscription {
    if (!CustomOrientationEmitter) {
        return { remove: () => {} };
    }

    const subscription = CustomOrientationEmitter.addListener(
        'onOrientationChange',
        (event: { orientation: OrientationType }) => {
            listener(event.orientation);
        }
    );

    listenerMap.set(listener, subscription);

    return {
        remove: () => {
            removeOrientationListener(listener);
        },
    };
}

/**
 * Remove orientation change listener.
 */
export function removeOrientationListener(listener: OrientationListener): void {
    const subscription = listenerMap.get(listener);
    if (subscription) {
        subscription.remove();
        listenerMap.delete(listener);
    }
}

/**
 * Device orientation listener aliases for backward compatibility.
 */
export const addDeviceOrientationListener = addOrientationListener;
export const removeDeviceOrientationListener = removeOrientationListener;

/**
 * Remove all listeners.
 */
export function removeAllListeners(): void {
    listenerMap.forEach(sub => sub.remove());
    listenerMap.clear();
}

export const Orientation = {
    lockToPortrait,
    lockToLandscape,
    lockToLandscapeLeft,
    lockToLandscapeRight,
    unlockAllOrientations,
    getOrientation,
    getInitialOrientation,
    addOrientationListener,
    removeOrientationListener,
    addDeviceOrientationListener,
    removeDeviceOrientationListener,
    removeAllListeners,
};

export default Orientation;
