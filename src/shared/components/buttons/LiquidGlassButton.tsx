/**
 * @file LiquidGlassButton.tsx
 * @description Native Liquid Glass Button powered by Kyant0 AndroidLiquidGlass Compose
 *              backdrop blur, lens refraction, continuous capsule shape, and spring physics,
 *              with graceful cross-platform fallback.
 */
import React, { useCallback } from 'react';
import {
    StyleSheet,
    View,
    ViewStyle,
    StyleProp,
    Platform,
    ActivityIndicator,
    TouchableOpacity,
} from 'react-native';
import { LiquidButtonView } from 'expo-liquid-glass-native';
import Ionicons from 'react-native-vector-icons/Ionicons';
import { useAppTheme } from '@/styles/themeContext';
import { colors } from '@/styles/colors';
import { useSettingsStore } from '@/core/store/settingsStore';
import { haptics } from '@/shared/utils/haptics';
import { Text } from '@/shared/components/typography/Text';

export interface LiquidGlassButtonProps {
    title?: string;
    children?: React.ReactNode;
    onPress?: () => void;
    tint?: string;
    surfaceColor?: string;
    titleColor?: string;
    fontSize?: number;
    blurRadius?: number;
    lensX?: number;
    lensY?: number;
    isInteractive?: boolean;
    containerBackgroundColor?: string;
    buttonHeight?: number;
    buttonWidth?: number;
    disabled?: boolean;
    loading?: boolean;
    disableHaptics?: boolean;
    style?: StyleProp<ViewStyle>;
}

/** Converts #RRGGBBAA to #AARRGGBB for Android Color.parseColor */
const normalizeHexColor = (color?: string): string | undefined => {
    if (!color || typeof color !== 'string') return color;
    if (color.startsWith('#') && color.length === 9) {
        const rrggbb = color.slice(1, 7);
        const aa = color.slice(7, 9);
        return `#${aa}${rrggbb}`;
    }
    return color;
};

export const LiquidGlassButton: React.FC<LiquidGlassButtonProps> = ({
    title,
    children,
    onPress,
    tint,
    surfaceColor,
    titleColor,
    fontSize = 16,
    blurRadius,
    lensX,
    lensY,
    isInteractive = true,
    containerBackgroundColor,
    buttonHeight = 56,
    buttonWidth,
    disabled = false,
    loading = false,
    disableHaptics = false,
    style,
}) => {
    const theme = useAppTheme();
    const liquidGlassEnabled = useSettingsStore(s => s.liquidGlassEnabled);

    const effectiveContainerBg = normalizeHexColor(
        containerBackgroundColor || theme.backgroundPrimary
    );
    const isInteractiveDisabled = disabled || loading;

    const handlePress = useCallback(() => {
        if (!isInteractiveDisabled && onPress) {
            if (!disableHaptics) {
                haptics.medium();
            }
            onPress();
        }
    }, [disableHaptics, isInteractiveDisabled, onPress]);

    if (Platform.OS === 'android' && liquidGlassEnabled) {
        return (
            <View
                style={[
                    styles.nativeContainer,
                    { height: buttonHeight, width: buttonWidth || '100%' },
                    isInteractiveDisabled && styles.disabled,
                    style,
                ]}
            >
                <LiquidButtonView
                    style={styles.nativeView}
                    title={children ? '' : title ?? ''}
                    titleColor={normalizeHexColor(titleColor)}
                    fontSize={fontSize}
                    tint={normalizeHexColor(tint)}
                    surfaceColor={normalizeHexColor(surfaceColor)}
                    blurRadius={blurRadius}
                    lensX={lensX}
                    lensY={lensY}
                    isInteractive={isInteractive && !isInteractiveDisabled}
                    containerBackgroundColor={effectiveContainerBg}
                    isDark={theme.isDark}
                    buttonHeight={buttonHeight}
                    buttonWidth={buttonWidth}
                    disabled={isInteractiveDisabled}
                    onPress={handlePress}
                />
                {children && (
                    <View style={styles.childrenOverlay} pointerEvents="none">
                        {children}
                    </View>
                )}
                {loading && (
                    <View style={styles.loadingOverlay} pointerEvents="none">
                        <ActivityIndicator size="small" color={titleColor || colors.white} />
                    </View>
                )}
            </View>
        );
    }

    const isCircle =
        buttonWidth !== undefined && buttonHeight !== undefined && buttonWidth === buttonHeight;

    return (
        <TouchableOpacity
            onPress={handlePress}
            activeOpacity={0.7}
            disabled={isInteractiveDisabled}
            style={[
                styles.fallbackButton,
                {
                    height: buttonHeight,
                    width: buttonWidth || '100%',
                    borderRadius: isCircle ? buttonHeight / 2 : 28,
                    backgroundColor:
                        tint ||
                        surfaceColor ||
                        (theme.isDark ? 'rgba(255, 255, 255, 0.12)' : 'rgba(0, 0, 0, 0.06)'),
                },
                isInteractiveDisabled && styles.disabled,
                style,
            ]}
        >
            {loading ? (
                <ActivityIndicator
                    size="small"
                    color={titleColor || (theme.isDark ? colors.white : theme.text)}
                />
            ) : children ? (
                children
            ) : title === 'backspace' || title === '⌫' ? (
                <Ionicons
                    name="backspace-outline"
                    size={24}
                    color={titleColor || (theme.isDark ? colors.white : theme.text)}
                />
            ) : (
                <Text
                    style={[
                        styles.fallbackText,
                        {
                            color: titleColor || (theme.isDark ? colors.white : theme.text),
                            fontSize,
                        },
                    ]}
                >
                    {title}
                </Text>
            )}
        </TouchableOpacity>
    );
};

const styles = StyleSheet.create({
    nativeContainer: {
        alignItems: 'center',
        justifyContent: 'center',
        position: 'relative',
    },
    nativeView: {
        width: '100%',
        height: '100%',
    },
    childrenOverlay: {
        position: 'absolute',
        top: 0,
        left: 0,
        right: 0,
        bottom: 0,
        alignItems: 'center',
        justifyContent: 'center',
    },
    loadingOverlay: {
        position: 'absolute',
        top: 0,
        left: 0,
        right: 0,
        bottom: 0,
        alignItems: 'center',
        justifyContent: 'center',
        backgroundColor: 'rgba(0, 0, 0, 0.15)',
    },
    fallbackButton: {
        borderRadius: 28,
        alignItems: 'center',
        justifyContent: 'center',
        paddingHorizontal: 24,
    },
    fallbackText: {
        fontWeight: '600',
    },
    disabled: {
        opacity: 0.5,
    },
});
