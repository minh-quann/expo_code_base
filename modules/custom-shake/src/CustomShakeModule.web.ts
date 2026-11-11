import { EventSubscription } from 'expo-modules-core';

export function addListener(_listener: () => void): EventSubscription {
    return {
        remove: () => {},
    };
}

export function startListening(): void {}
export function stopListening(): void {}
export function setThreshold(_threshold: number): void {}

const CustomShake = {
    addListener,
    addShakeListener: addListener,
    startListening,
    stopListening,
    setThreshold,
};

export default CustomShake;
