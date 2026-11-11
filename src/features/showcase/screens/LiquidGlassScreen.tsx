/**
 * @file LiquidGlassScreen.tsx
 * @description Interactive playground for Liquid Glass buttons, native toggles, Skia shaders,
 *              waterdrop toasts, and Jetpack Compose / fallback confirmation modals.
 */
import React, { useState, useCallback } from 'react';
import { ScrollView, View, TouchableOpacity, StyleSheet, Platform } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import Ionicons from 'react-native-vector-icons/Ionicons';
import {
    Text,
    GlassCard,
    LiquidGlassButton,
    ToggleSwitch,
    LiquidGlassConfirmationModal,
    Toast,
} from '@/shared/components';
import { ShowcaseHeader } from '@/features/showcase/components/ShowcaseHeader';
import { ShaderBackdrop } from '@/features/showcase/components/ShaderBackdrop';
import { useAppTheme } from '@/styles/themeContext';
import { useSettingsStore, type ShaderPreset } from '@/core/store/settingsStore';
import { borderRadius, spacing } from '@/styles';
import { Colors } from '@/styles/colors';

interface ShaderOption {
    key: ShaderPreset;
    label: string;
    icon: React.ComponentProps<typeof Ionicons>['name'];
}

const SHADER_OPTIONS: ReadonlyArray<ShaderOption> = [
    { key: 'iridescent', label: 'Iridescent', icon: 'color-palette-outline' },
    { key: 'gradient', label: 'Domain Warp', icon: 'water-outline' },
    { key: 'bubbles', label: 'Bubbles', icon: 'ellipse-outline' },
];

export const LiquidGlassScreen: React.FC = () => {
    const insets = useSafeAreaInsets();
    const theme = useAppTheme();
    const styles = getStyles(theme);

    const liquidGlassEnabled = useSettingsStore(state => state.liquidGlassEnabled);
    const liquidGlassToggleEnabled = useSettingsStore(state => state.liquidGlassToggleEnabled);
    const hapticEnabled = useSettingsStore(state => state.hapticEnabled);
    const soundEnabled = useSettingsStore(state => state.soundEnabled);
    const shaderPreset = useSettingsStore(state => state.shaderPreset);

    const setLiquidGlassEnabled = useSettingsStore(state => state.setLiquidGlassEnabled);
    const setLiquidGlassToggleEnabled = useSettingsStore(
        state => state.setLiquidGlassToggleEnabled
    );
    const setHapticEnabled = useSettingsStore(state => state.setHapticEnabled);
    const setSoundEnabled = useSettingsStore(state => state.setSoundEnabled);
    const setShaderPreset = useSettingsStore(state => state.setShaderPreset);

    const [modalVisible, setModalVisible] = useState(false);
    const [modalPosition, setModalPosition] = useState<'bottom' | 'center'>('bottom');
    const [demoSwitch, setDemoSwitch] = useState(true);
    const [buttonLoading, setButtonLoading] = useState(false);

    const openModal = useCallback((position: 'bottom' | 'center') => {
        setModalPosition(position);
        setModalVisible(true);
    }, []);

    const handleAsyncButtonPress = useCallback(() => {
        setButtonLoading(true);
        setTimeout(() => {
            setButtonLoading(false);
            Toast.show({
                type: 'success',
                text1: 'Liquid Glass Action',
                text2: 'Async capsule interaction finished cleanly.',
            });
        }, 1200);
    }, []);

    const showToastVariant = useCallback(
        (type: 'success' | 'error' | 'info' | 'update_progress') => {
            const messages: Record<
                'success' | 'error' | 'info' | 'update_progress',
                { text1: string; text2: string; progress?: number }
            > = {
                success: {
                    text1: 'Synced Successfully',
                    text2: 'Waterdrop morph animation with spring physics',
                },
                error: {
                    text1: 'Connection Timeout',
                    text2: 'Tap X or swipe upward to dismiss toast',
                },
                info: {
                    text1: 'Skia Shader Active',
                    text2: `Rendering ${shaderPreset} pipeline at display refresh rate`,
                },
                update_progress: {
                    text1: 'Downloading Bundle',
                    text2: 'Streaming chunk 64% over native transport',
                    progress: 64,
                },
            };

            const payload = messages[type];
            Toast.show({
                type,
                text1: payload.text1,
                text2: payload.text2,
                progress: payload.progress,
            });
        },
        [shaderPreset]
    );

    const androidApiNote =
        Platform.OS === 'android'
            ? `Android API ${Platform.Version} (${Number(Platform.Version) >= 31 ? 'RenderEffect refraction active' : 'Blur/tint fallback active'})`
            : 'iOS spring geometry & translucent fallback active';

    return (
        <ShaderBackdrop>
            <ScrollView
                contentContainerStyle={[
                    styles.scrollContent,
                    { paddingTop: insets.top + spacing.md },
                ]}
                showsVerticalScrollIndicator={false}
            >
                <ShowcaseHeader
                    badge="Liquid Glass + Skia"
                    title="Liquid Glass Playground"
                    subtitle={androidApiNote}
                />

                {/* Skia Shader Selector */}
                <GlassCard style={styles.sectionCard}>
                    <Text style={styles.sectionTitle}>Skia Background Shader</Text>
                    <Text style={styles.sectionDesc}>
                        Select a GLSL RuntimeEffect pipeline driven by Reanimated shared values.
                    </Text>
                    <View style={styles.chipRow}>
                        {SHADER_OPTIONS.map(option => {
                            const active = shaderPreset === option.key;
                            return (
                                <TouchableOpacity
                                    key={option.key}
                                    onPress={() => setShaderPreset(option.key)}
                                    activeOpacity={0.8}
                                    style={[
                                        styles.shaderChip,
                                        active && {
                                            backgroundColor: theme.primary,
                                            borderColor: theme.primary,
                                        },
                                    ]}
                                >
                                    <Ionicons
                                        name={option.icon}
                                        size={15}
                                        color={active ? theme.white : theme.text}
                                    />
                                    <Text
                                        style={[
                                            styles.shaderChipText,
                                            active && { color: theme.white },
                                        ]}
                                    >
                                        {option.label}
                                    </Text>
                                </TouchableOpacity>
                            );
                        })}
                    </View>
                </GlassCard>

                {/* Native Glass Switches */}
                <GlassCard style={styles.sectionCard}>
                    <Text style={styles.sectionTitle}>Native Controls & Refraction</Text>

                    <View style={styles.settingRow}>
                        <View style={styles.settingCopy}>
                            <Text style={styles.settingLabel}>Liquid Glass Effect</Text>
                            <Text style={styles.settingHint}>
                                Compose backdrop blur & specular lens refraction
                            </Text>
                        </View>
                        <ToggleSwitch
                            value={liquidGlassEnabled}
                            onValueChange={setLiquidGlassEnabled}
                        />
                    </View>

                    <View style={styles.divider} />

                    <View style={styles.settingRow}>
                        <View style={styles.settingCopy}>
                            <Text style={styles.settingLabel}>Liquid Toggle View</Text>
                            <Text style={styles.settingHint}>
                                Native Jetpack Compose thumb scale magnification
                            </Text>
                        </View>
                        <ToggleSwitch
                            value={liquidGlassToggleEnabled}
                            onValueChange={setLiquidGlassToggleEnabled}
                        />
                    </View>

                    <View style={styles.divider} />

                    <View style={styles.settingRow}>
                        <View style={styles.settingCopy}>
                            <Text style={styles.settingLabel}>Haptic & Audio Feedback</Text>
                            <Text style={styles.settingHint}>
                                Demo state: {demoSwitch ? 'Armed' : 'Muted'}
                            </Text>
                        </View>
                        <ToggleSwitch
                            value={demoSwitch}
                            trackColor={theme.teal[500]}
                            onValueChange={val => {
                                setDemoSwitch(val);
                                setHapticEnabled(val);
                                setSoundEnabled(val);
                            }}
                        />
                    </View>

                    <Text style={styles.metaLine}>
                        Haptics: {hapticEnabled ? 'ON' : 'OFF'} | Sound:{' '}
                        {soundEnabled ? 'ON' : 'OFF'}
                    </Text>
                </GlassCard>

                {/* Liquid Glass Buttons */}
                <GlassCard style={styles.sectionCard}>
                    <Text style={styles.sectionTitle}>LiquidGlassButton Capsules</Text>
                    <View style={styles.stack}>
                        <LiquidGlassButton
                            title="Primary Refraction Capsule"
                            tint={theme.primary}
                            containerBackgroundColor={theme.backgroundPrimary}
                            onPress={() => showToastVariant('info')}
                        />
                        <LiquidGlassButton
                            title={buttonLoading ? 'Processing...' : 'Async Lens Action'}
                            tint={theme.teal[600]}
                            loading={buttonLoading}
                            containerBackgroundColor={theme.backgroundPrimary}
                            onPress={handleAsyncButtonPress}
                        />
                        <LiquidGlassButton
                            title="Violet Accent Glass"
                            tint={theme.secondary}
                            containerBackgroundColor={theme.backgroundPrimary}
                            onPress={() => showToastVariant('success')}
                        />
                    </View>
                </GlassCard>

                {/* Toasts & Modals */}
                <GlassCard style={styles.sectionCard}>
                    <Text style={styles.sectionTitle}>Waterdrop Toast & Glass Modals</Text>
                    <View style={styles.toastGrid}>
                        <LiquidGlassButton
                            title="Success"
                            tint={theme.success}
                            style={styles.halfBtn}
                            onPress={() => showToastVariant('success')}
                        />
                        <LiquidGlassButton
                            title="Error"
                            tint={theme.error}
                            style={styles.halfBtn}
                            onPress={() => showToastVariant('error')}
                        />
                        <LiquidGlassButton
                            title="Progress"
                            tint={theme.info}
                            style={styles.halfBtn}
                            onPress={() => showToastVariant('update_progress')}
                        />
                        <LiquidGlassButton
                            title="Bottom Modal"
                            tint={theme.primaryDark}
                            style={styles.halfBtn}
                            onPress={() => openModal('bottom')}
                        />
                    </View>
                    <LiquidGlassButton
                        title="Open Center Glass Confirmation Modal"
                        tint={theme.secondaryDark}
                        style={styles.fullTopSpacing}
                        onPress={() => openModal('center')}
                    />
                </GlassCard>
            </ScrollView>

            <LiquidGlassConfirmationModal
                visible={modalVisible}
                position={modalPosition}
                title="Confirm Liquid Action"
                message="Uses Jetpack Compose RenderEffect bottom/center modal on Android with translucent parity on iOS."
                confirmText="Proceed"
                cancelText="Dismiss"
                successMessage="Confirmed via LiquidGlassConfirmationModal!"
                onConfirm={() => {
                    setModalVisible(false);
                }}
                onCancel={() => setModalVisible(false)}
            />
        </ShaderBackdrop>
    );
};

const getStyles = (theme: Colors) =>
    StyleSheet.create({
        scrollContent: {
            paddingHorizontal: spacing.md,
            paddingBottom: 120,
        },
        sectionCard: {
            marginBottom: spacing.md,
        },
        sectionTitle: {
            fontSize: 16,
            fontWeight: '700',
            color: theme.text,
            marginBottom: 4,
        },
        sectionDesc: {
            fontSize: 13,
            color: theme.textSecondary,
            marginBottom: spacing.sm,
        },
        chipRow: {
            flexDirection: 'row',
            flexWrap: 'wrap',
            gap: spacing.sm,
        },
        shaderChip: {
            flexDirection: 'row',
            alignItems: 'center',
            gap: 6,
            paddingHorizontal: 12,
            paddingVertical: 8,
            borderRadius: borderRadius.full,
            backgroundColor: theme.glass.buttonBg,
            borderWidth: 1,
            borderColor: theme.glass.buttonBorder,
        },
        shaderChipText: {
            fontSize: 13,
            fontWeight: '600',
            color: theme.text,
        },
        settingRow: {
            flexDirection: 'row',
            alignItems: 'center',
            justifyContent: 'space-between',
            paddingVertical: 6,
            gap: spacing.sm,
        },
        settingCopy: {
            flex: 1,
        },
        settingLabel: {
            fontSize: 15,
            fontWeight: '600',
            color: theme.text,
        },
        settingHint: {
            fontSize: 12,
            color: theme.textSecondary,
            marginTop: 2,
        },
        divider: {
            height: 1,
            backgroundColor: theme.border,
            marginVertical: spacing.xs,
        },
        metaLine: {
            fontSize: 12,
            color: theme.textSecondary,
            marginTop: spacing.xs,
        },
        stack: {
            gap: spacing.sm,
            marginTop: spacing.sm,
        },
        toastGrid: {
            flexDirection: 'row',
            flexWrap: 'wrap',
            gap: spacing.sm,
            marginTop: spacing.sm,
        },
        halfBtn: {
            width: '48%',
        },
        fullTopSpacing: {
            marginTop: spacing.sm,
        },
    });
