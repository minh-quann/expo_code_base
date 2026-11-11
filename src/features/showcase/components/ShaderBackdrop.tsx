/**
 * @file ShaderBackdrop.tsx
 * @description Renders the active Skia shader backdrop behind showcase screens based on store preset.
 */
import React from 'react';
import { View, StyleSheet } from 'react-native';
import {
    FloatingBubblesShader,
    GradientShaderBackground,
    IridescentMeshBackground,
} from '@/shared/components';
import { useAppTheme } from '@/styles/themeContext';
import { useSettingsStore, type ShaderPreset } from '@/core/store/settingsStore';

const renderShaderLayer = (preset: ShaderPreset): React.ReactNode => {
    switch (preset) {
        case 'iridescent':
            return <IridescentMeshBackground blur={28} />;
        case 'gradient':
            return <GradientShaderBackground />;
        case 'bubbles':
            return <FloatingBubblesShader />;
    }
};

export interface ShaderBackdropProps {
    children: React.ReactNode;
}

export const ShaderBackdrop: React.FC<ShaderBackdropProps> = ({ children }) => {
    const theme = useAppTheme();
    const shaderPreset = useSettingsStore(state => state.shaderPreset);

    return (
        <View style={[styles.root, { backgroundColor: theme.backgroundPrimary }]}>
            {renderShaderLayer(shaderPreset)}
            {children}
        </View>
    );
};

const styles = StyleSheet.create({
    root: {
        flex: 1,
    },
});
