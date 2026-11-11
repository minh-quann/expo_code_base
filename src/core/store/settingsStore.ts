import { create } from 'zustand';
import { immer } from 'zustand/middleware/immer';

export type ShaderPreset = 'iridescent' | 'gradient' | 'bubbles';

export interface SettingsState {
    isDarkMode: boolean;
    liquidGlassEnabled: boolean;
    liquidGlassToggleEnabled: boolean;
    hapticEnabled: boolean;
    soundEnabled: boolean;
    shaderPreset: ShaderPreset;
    setDarkMode: (enabled: boolean) => void;
    toggleDarkMode: () => void;
    setLiquidGlassEnabled: (enabled: boolean) => void;
    setLiquidGlassToggleEnabled: (enabled: boolean) => void;
    setHapticEnabled: (enabled: boolean) => void;
    setSoundEnabled: (enabled: boolean) => void;
    setShaderPreset: (preset: ShaderPreset) => void;
}

/**
 * Global application preferences backed by Zustand + Immer middleware.
 * Always consume state using atomic selectors to minimize unnecessary re-renders.
 */
export const useSettingsStore = create<SettingsState>()(
    immer(set => ({
        isDarkMode: false,
        liquidGlassEnabled: true,
        liquidGlassToggleEnabled: true,
        hapticEnabled: true,
        soundEnabled: false,
        shaderPreset: 'iridescent',

        setDarkMode: (enabled: boolean) =>
            set(state => {
                state.isDarkMode = enabled;
            }),

        toggleDarkMode: () =>
            set(state => {
                state.isDarkMode = !state.isDarkMode;
            }),

        setLiquidGlassEnabled: (enabled: boolean) =>
            set(state => {
                state.liquidGlassEnabled = enabled;
            }),

        setLiquidGlassToggleEnabled: (enabled: boolean) =>
            set(state => {
                state.liquidGlassToggleEnabled = enabled;
            }),

        setHapticEnabled: (enabled: boolean) =>
            set(state => {
                state.hapticEnabled = enabled;
            }),

        setSoundEnabled: (enabled: boolean) =>
            set(state => {
                state.soundEnabled = enabled;
            }),

        setShaderPreset: (preset: ShaderPreset) =>
            set(state => {
                state.shaderPreset = preset;
            }),
    }))
);
