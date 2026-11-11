import React, { useEffect, useRef } from 'react';
import {
    StyleSheet,
    StyleProp,
    ViewStyle,
    Platform,
    View,
    TouchableOpacity,
    Animated,
} from 'react-native';
import { LiquidToggleView } from 'expo-liquid-glass-native';
import { useAppTheme } from '@/styles/themeContext';
import { useSettingsStore } from '@/core/store/settingsStore';
import { haptics } from '@/shared/utils/haptics';

export interface ToggleSwitchProps {
    value: boolean;
    onValueChange: (val: boolean) => void;
    trackColor?: string;
    trackOffColor?: string;
    style?: StyleProp<ViewStyle>;
    disabled?: boolean;
    loading?: boolean;
    pressedScale?: number;
    trackWidth?: number;
    trackHeight?: number;
    thumbWidth?: number;
    thumbHeight?: number;
    containerBackgroundColor?: string;
}

/**
 * Universal Toggle Switch supporting Jetpack Compose Liquid Glass refraction on Android
 * and spring-animated geometric parity on iOS or fallback mode.
 */
export const ToggleSwitch: React.FC<ToggleSwitchProps> = React.memo(
    ({
        value,
        onValueChange,
        trackColor,
        trackOffColor,
        style,
        disabled = false,
        loading = false,
        pressedScale = 1.65,
        trackWidth = 52,
        trackHeight = 32,
        thumbWidth = 28,
        thumbHeight = 28,
        containerBackgroundColor,
    }) => {
        const theme = useAppTheme();
        const liquidGlassToggleEnabled = useSettingsStore(s => s.liquidGlassToggleEnabled);
        const effectiveTrackColor = trackColor || (theme.isDark ? '#30D158' : '#34C759');
        const effectiveTrackOffColor =
            trackOffColor ||
            (theme.isDark ? 'rgba(120, 120, 128, 0.36)' : 'rgba(120, 120, 120, 0.20)');
        const effectiveContainerBg = containerBackgroundColor || theme.backgroundPrimary;
        const isInteractiveDisabled = disabled || loading;
        const useLiquidToggle = Platform.OS === 'android' && liquidGlassToggleEnabled;

        const animX = useRef(new Animated.Value(value ? 1 : 0)).current;

        useEffect(() => {
            Animated.spring(animX, {
                toValue: value ? 1 : 0,
                useNativeDriver: true,
                bounciness: 4,
                speed: 18,
            }).start();
        }, [value, animX]);

        const maxTranslateX = trackWidth - thumbWidth - 4;
        const translateX = animX.interpolate({
            inputRange: [0, 1],
            outputRange: [0, maxTranslateX],
        });

        return (
            <View style={[styles.container, style]}>
                {useLiquidToggle ? (
                    <LiquidToggleView
                        style={styles.nativeToggle}
                        value={value}
                        trackColor={effectiveTrackColor}
                        trackOffColor={effectiveTrackOffColor}
                        containerBackgroundColor={effectiveContainerBg}
                        isDark={theme.isDark}
                        trackWidth={trackWidth}
                        trackHeight={trackHeight}
                        thumbWidth={thumbWidth}
                        thumbHeight={thumbHeight}
                        pressedScale={pressedScale}
                        disabled={isInteractiveDisabled}
                        onValueChange={(event: { nativeEvent: { value: boolean } }) => {
                            haptics.medium();
                            onValueChange(event.nativeEvent.value);
                        }}
                    />
                ) : (
                    <TouchableOpacity
                        activeOpacity={0.9}
                        disabled={isInteractiveDisabled}
                        onPress={() => {
                            haptics.medium();
                            onValueChange(!value);
                        }}
                        style={[
                            styles.fallbackTrack,
                            {
                                width: trackWidth,
                                height: trackHeight,
                                borderRadius: trackHeight / 2,
                                backgroundColor: effectiveTrackOffColor,
                            },
                        ]}
                    >
                        <Animated.View
                            pointerEvents="none"
                            style={[
                                StyleSheet.absoluteFill,
                                {
                                    backgroundColor: effectiveTrackColor,
                                    borderRadius: trackHeight / 2,
                                    opacity: animX,
                                },
                            ]}
                        />
                        <Animated.View
                            style={[
                                styles.fallbackThumb,
                                {
                                    width: thumbWidth,
                                    height: thumbHeight,
                                    borderRadius: thumbHeight / 2,
                                    backgroundColor: theme.white,
                                    transform: [{ translateX }],
                                },
                            ]}
                        />
                    </TouchableOpacity>
                )}
            </View>
        );
    }
);

ToggleSwitch.displayName = 'ToggleSwitch';

export const AppToggle = ToggleSwitch;
export default ToggleSwitch;

const styles = StyleSheet.create({
    container: {
        width: 68,
        height: 52,
        justifyContent: 'center',
        alignItems: 'center',
    },
    nativeToggle: {
        width: 68,
        height: 52,
    },
    fallbackTrack: {
        padding: 2,
        justifyContent: 'center',
    },
    fallbackThumb: {},
});
