/**
 * @file sounds.ts
 * @description Safe notification sound utility powered by the local CustomSoundPlayer native module.
 */
import { useSettingsStore } from '@/core/store/settingsStore';
import CustomSoundPlayer from '@modules/custom-sound-player/src';

export type SoundType = 'success' | 'error';

const SOUND_FILES: Record<SoundType, string> = {
    success: 'success.mp3',
    error: 'error.mp3',
};

let preloaded = false;

const ensurePreloaded = (): void => {
    if (preloaded) return;
    preloaded = true;
    try {
        CustomSoundPlayer.preloadSound(SOUND_FILES.success);
        CustomSoundPlayer.preloadSound(SOUND_FILES.error);
    } catch {
        // Gracefully ignore when running without native sound assets bundled
    }
};

export const playSound = (type: SoundType): void => {
    if (!useSettingsStore.getState().soundEnabled) return;
    ensurePreloaded();
    const fileName = SOUND_FILES[type];
    if (fileName) {
        try {
            CustomSoundPlayer.playSound(fileName, 0.8);
        } catch {
            // Safe fallback if native audio resource is not present in bundle
        }
    }
};

export const stopSound = (type?: SoundType): void => {
    const fileName = type ? SOUND_FILES[type] : undefined;
    try {
        CustomSoundPlayer.stopSound(fileName);
    } catch {
        // Safe fallback on web/simulator
    }
};
