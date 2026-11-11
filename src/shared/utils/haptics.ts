/**
 * @file haptics.ts
 * @description Centralized haptic feedback utilities synced with settingsStore
 */
import * as Haptics from 'expo-haptics';
import { useSettingsStore } from '@/core/store/settingsStore';

/** Guard execution unless haptic feedback is enabled in user settings */
const withGuard = (fn: () => void | Promise<void>): void => {
    if (!useSettingsStore.getState().hapticEnabled) return;
    Promise.resolve(fn()).catch(() => {
        // Ignore unsupported haptic hardware errors on simulators/emulators
    });
};

export const haptics = {
    light: (): void => withGuard(() => Haptics.impactAsync(Haptics.ImpactFeedbackStyle.Light)),
    medium: (): void => withGuard(() => Haptics.impactAsync(Haptics.ImpactFeedbackStyle.Medium)),
    heavy: (): void => withGuard(() => Haptics.impactAsync(Haptics.ImpactFeedbackStyle.Heavy)),
    success: (): void =>
        withGuard(() => Haptics.notificationAsync(Haptics.NotificationFeedbackType.Success)),
    error: (): void =>
        withGuard(() => Haptics.notificationAsync(Haptics.NotificationFeedbackType.Error)),
    warning: (): void =>
        withGuard(() => Haptics.notificationAsync(Haptics.NotificationFeedbackType.Warning)),
    selection: (): void => withGuard(() => Haptics.selectionAsync()),
};
