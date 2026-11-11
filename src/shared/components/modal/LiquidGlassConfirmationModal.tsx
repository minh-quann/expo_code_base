/**
 * @file LiquidGlassConfirmationModal.tsx
 * @description Liquid Glass Confirmation Modal delegating to Jetpack Compose
 *              LiquidConfirmationModalView on Android with cross-platform Glass fallback.
 */
import React, { useCallback } from 'react';
import { StyleSheet, Platform, View, Modal, Pressable, TouchableOpacity } from 'react-native';
import { LiquidConfirmationModalView } from 'expo-liquid-glass-native';
import Ionicons from 'react-native-vector-icons/Ionicons';
import { useAppTheme } from '@/styles/themeContext';
import { useSettingsStore } from '@/core/store/settingsStore';
import { usePreventDoubleTap } from '@/shared/hooks/usePreventDoubleTap';
import { Toast } from '@/shared/components/toast/WaterdropToast';
import { Text } from '@/shared/components/typography/Text';
import { LiquidGlassButton } from '@/shared/components/buttons/LiquidGlassButton';
import { colors } from '@/styles/colors';

export interface LiquidGlassConfirmationModalProps {
    visible: boolean;
    onConfirm: () => void | Promise<void>;
    onCancel: () => void;
    title?: string;
    message?: string;
    confirmText?: string;
    cancelText?: string;
    successMessage?: string;
    showSuccessToast?: boolean;
    confirmingText?: string;
    position?: 'bottom' | 'center';
}

export const LiquidGlassConfirmationModal: React.FC<LiquidGlassConfirmationModalProps> = ({
    visible,
    onConfirm,
    onCancel,
    title = 'Confirm Action',
    message = 'Are you sure you want to proceed with this action?',
    confirmText = 'Confirm',
    cancelText = 'Cancel',
    successMessage = 'Action completed successfully',
    showSuccessToast = true,
    confirmingText,
    position = 'bottom',
}) => {
    const theme = useAppTheme();
    const liquidGlassEnabled = useSettingsStore(s => s.liquidGlassEnabled);

    const [safeConfirm, isConfirming] = usePreventDoubleTap(async () => {
        try {
            await onConfirm();
            if (showSuccessToast) {
                setTimeout(() => {
                    Toast.show({
                        type: 'success',
                        text1: successMessage,
                        visibilityTime: 3000,
                    });
                }, 250);
            }
        } catch {
            // Upstream handler manages async error reporting
        }
    }, 1000);

    const handleConfirm = useCallback(() => {
        safeConfirm();
    }, [safeConfirm]);

    const handleCancel = useCallback(() => {
        if (!isConfirming) {
            onCancel();
        }
    }, [isConfirming, onCancel]);

    if (Platform.OS === 'android' && liquidGlassEnabled) {
        if (!visible) return null;
        return (
            <Modal
                transparent
                visible={visible}
                animationType="none"
                statusBarTranslucent
                onRequestClose={handleCancel}
            >
                <LiquidConfirmationModalView
                    style={styles.nativeModalView}
                    visible={visible}
                    position={position}
                    title={title}
                    message={message}
                    confirmText={isConfirming && confirmingText ? confirmingText : confirmText}
                    cancelText={cancelText}
                    containerBackgroundColor={theme.backgroundPrimary}
                    isDark={theme.isDark}
                    onConfirm={handleConfirm}
                    onCancel={handleCancel}
                />
            </Modal>
        );
    }

    if (!visible) return null;

    return (
        <Modal
            transparent
            visible={visible}
            animationType="fade"
            statusBarTranslucent
            onRequestClose={handleCancel}
        >
            <View
                style={[
                    styles.fallbackRoot,
                    position === 'bottom' ? styles.fallbackRootBottom : styles.fallbackRootCenter,
                ]}
            >
                <Pressable style={styles.fallbackBackdrop} onPress={handleCancel} />
                <View
                    style={[
                        styles.fallbackCard,
                        position === 'bottom'
                            ? styles.fallbackCardBottom
                            : styles.fallbackCardCenter,
                        {
                            backgroundColor: theme.isDark ? '#1E293B' : '#FFFFFF',
                        },
                    ]}
                >
                    <View style={styles.fallbackHeader}>
                        <Text style={[styles.fallbackTitle, { color: theme.text }]}>{title}</Text>
                        <TouchableOpacity onPress={handleCancel} style={styles.fallbackClose}>
                            <Ionicons name="close" size={20} color={theme.textSecondary} />
                        </TouchableOpacity>
                    </View>

                    <Text style={[styles.fallbackMessage, { color: theme.textSecondary }]}>
                        {message}
                    </Text>

                    <View style={styles.fallbackButtons}>
                        <View style={styles.buttonCol}>
                            <LiquidGlassButton
                                title={cancelText}
                                titleColor={theme.isDark ? '#E2E8F0' : '#1E293B'}
                                tint="transparent"
                                buttonHeight={48}
                                disabled={isConfirming}
                                onPress={handleCancel}
                            />
                        </View>
                        <View style={styles.buttonCol}>
                            <LiquidGlassButton
                                title={
                                    isConfirming && confirmingText ? confirmingText : confirmText
                                }
                                tint={colors.primary}
                                titleColor="#FFFFFF"
                                buttonHeight={48}
                                loading={isConfirming}
                                disabled={isConfirming}
                                onPress={handleConfirm}
                            />
                        </View>
                    </View>
                </View>
            </View>
        </Modal>
    );
};

const styles = StyleSheet.create({
    nativeModalView: {
        flex: 1,
        width: '100%',
        height: '100%',
    },
    fallbackRoot: {
        flex: 1,
    },
    fallbackRootCenter: {
        justifyContent: 'center',
        alignItems: 'center',
    },
    fallbackRootBottom: {
        justifyContent: 'flex-end',
        alignItems: 'center',
    },
    fallbackBackdrop: {
        ...StyleSheet.absoluteFill,
        backgroundColor: 'rgba(0, 0, 0, 0.4)',
    },
    fallbackCard: {
        borderRadius: 36,
        padding: 24,
        shadowColor: '#000',
        shadowOffset: { width: 0, height: 10 },
        shadowOpacity: 0.2,
        shadowRadius: 20,
        elevation: 10,
    },
    fallbackCardCenter: {
        width: '86%',
    },
    fallbackCardBottom: {
        width: '92%',
        marginBottom: 24,
    },
    fallbackHeader: {
        flexDirection: 'row',
        alignItems: 'center',
        justifyContent: 'space-between',
        marginBottom: 12,
    },
    fallbackTitle: {
        fontSize: 20,
        fontWeight: '700',
    },
    fallbackClose: {
        padding: 4,
    },
    fallbackMessage: {
        fontSize: 15,
        marginBottom: 24,
    },
    fallbackButtons: {
        flexDirection: 'row',
        gap: 12,
    },
    buttonCol: {
        flex: 1,
    },
});
