/**
 * @file Button.tsx
 * @description Standardized Button component with variant, size, haptic, and Ionicons support
 */
import React, { type ComponentProps } from 'react';
import {
    ActivityIndicator,
    StyleSheet,
    TouchableOpacity,
    View,
    ViewStyle,
    TextStyle,
    StyleProp,
} from 'react-native';
import Ionicons from 'react-native-vector-icons/Ionicons';
import { borderRadius, sizes, spacing, typography } from '@/styles';
import { useAppTheme } from '@/styles/themeContext';
import { Colors } from '@/styles/colors';
import { haptics } from '@/shared/utils/haptics';
import { Text } from '@/shared/components/typography/Text';

export type ButtonVariant = 'primary' | 'outline' | 'ghost' | 'text';
export type ButtonSize = 'small' | 'medium' | 'large';
export type IoniconName = ComponentProps<typeof Ionicons>['name'];

export interface ButtonProps {
    title: string;
    onPress: () => void;
    variant?: ButtonVariant;
    size?: ButtonSize;
    loading?: boolean;
    disabled?: boolean;
    fullWidth?: boolean;
    iconLeft?: IoniconName;
    iconRight?: IoniconName;
    renderLeftIcon?: React.ReactNode;
    style?: StyleProp<ViewStyle>;
    textStyle?: StyleProp<TextStyle>;
    adjustsFontSizeToFit?: boolean;
    pressRetentionOffset?: { top: number; bottom: number; left: number; right: number };
    hitSlop?: { top: number; bottom: number; left: number; right: number } | number;
    delayPressIn?: number;
}

export function Button({
    title,
    onPress,
    variant = 'primary',
    size = 'medium',
    loading = false,
    disabled = false,
    fullWidth = false,
    iconLeft,
    iconRight,
    renderLeftIcon,
    style,
    textStyle,
    adjustsFontSizeToFit = false,
    pressRetentionOffset,
    hitSlop,
    delayPressIn,
}: ButtonProps) {
    const theme = useAppTheme();
    const styles = getStyles(theme);

    const isDisabled = disabled || loading;

    const flattenedStyle = StyleSheet.flatten(style);
    const autoBorderColor =
        variant === 'primary' && flattenedStyle?.backgroundColor && !flattenedStyle?.borderColor
            ? { borderColor: flattenedStyle.backgroundColor }
            : null;

    const buttonStyles = [
        styles.button,
        styles[variant],
        styles[`${size}Size`],
        fullWidth && styles.fullWidth,
        isDisabled && styles.disabled,
        autoBorderColor,
        style,
    ];

    const textStyles = [
        styles.buttonText,
        styles[`${variant}Text`],
        styles[`${size}Text`],
        isDisabled && styles.disabledText,
        textStyle,
    ];

    const getIconColor = (): string => {
        if (isDisabled) return theme.textTertiary;
        switch (variant) {
            case 'primary':
                return theme.white;
            case 'outline':
                return theme.text;
            case 'ghost':
            case 'text':
                return theme.primary;
            default:
                return theme.white;
        }
    };

    const getIconSize = (): number => {
        switch (size) {
            case 'small':
                return sizes.icon.sm;
            case 'large':
                return sizes.icon.lg;
            case 'medium':
            default:
                return sizes.icon.md;
        }
    };

    const iconColor = getIconColor();
    const iconSize = getIconSize();
    const flattenedTextStyle = StyleSheet.flatten(textStyle);

    return (
        <TouchableOpacity
            style={buttonStyles}
            onPress={() => {
                haptics.light();
                onPress();
            }}
            disabled={isDisabled}
            activeOpacity={0.7}
            delayPressIn={delayPressIn ?? 0}
            pressRetentionOffset={
                pressRetentionOffset ?? { top: 250, bottom: 250, left: 100, right: 100 }
            }
            hitSlop={hitSlop ?? { top: 6, bottom: 6, left: 6, right: 6 }}
        >
            {loading ? (
                <ActivityIndicator
                    size="small"
                    color={
                        flattenedTextStyle?.color ||
                        (variant === 'primary'
                            ? theme.white
                            : variant === 'outline'
                            ? theme.text
                            : theme.primary)
                    }
                />
            ) : (
                <View style={styles.content}>
                    {renderLeftIcon ? (
                        <View style={styles.iconLeft}>{renderLeftIcon}</View>
                    ) : (
                        iconLeft && (
                            <Ionicons
                                name={iconLeft}
                                size={iconSize}
                                color={iconColor}
                                style={styles.iconLeft}
                            />
                        )
                    )}
                    <Text
                        style={textStyles}
                        maxFontSizeMultiplier={1.1}
                        numberOfLines={1}
                        adjustsFontSizeToFit={adjustsFontSizeToFit}
                    >
                        {title}
                    </Text>
                    {iconRight && (
                        <Ionicons
                            name={iconRight}
                            size={iconSize}
                            color={iconColor}
                            style={styles.iconRight}
                        />
                    )}
                </View>
            )}
        </TouchableOpacity>
    );
}

const getStyles = (theme: Colors) =>
    StyleSheet.create({
        button: {
            flexDirection: 'row',
            alignItems: 'center',
            justifyContent: 'center',
            borderRadius: borderRadius.full,
            borderWidth: 1,
            borderColor: 'transparent',
        },
        primary: {
            backgroundColor: theme.primary,
            borderColor: theme.primary,
        },
        outline: {
            backgroundColor: theme.background,
            borderColor: theme.border,
        },
        ghost: {
            backgroundColor: 'transparent',
            borderColor: theme.primary,
        },
        text: {
            backgroundColor: 'transparent',
            borderColor: 'transparent',
            borderWidth: 0,
        },
        smallSize: {
            minHeight: sizes.button.sm,
            paddingHorizontal: spacing.md,
            paddingVertical: spacing.xs,
        },
        mediumSize: {
            minHeight: sizes.button.md,
            paddingHorizontal: 14,
            paddingVertical: spacing.sm,
        },
        largeSize: {
            minHeight: sizes.button.lg,
            paddingHorizontal: spacing.xl,
            paddingVertical: spacing.md,
        },
        buttonText: {
            fontWeight: typography.fontWeight.medium,
            textAlign: 'center',
        },
        primaryText: {
            color: theme.white,
        },
        outlineText: {
            color: theme.text,
        },
        ghostText: {
            color: theme.primary,
        },
        textText: {
            color: theme.primary,
        },
        smallText: {
            fontSize: typography.fontSize.sm,
        },
        mediumText: {
            fontSize: typography.fontSize.base,
        },
        largeText: {
            fontSize: typography.fontSize.lg,
        },
        content: {
            flexDirection: 'row',
            alignItems: 'center',
            justifyContent: 'center',
        },
        iconLeft: {
            marginRight: spacing.xs,
        },
        iconRight: {
            marginLeft: spacing.xs,
        },
        disabled: {
            opacity: 0.5,
        },
        disabledText: {
            opacity: 0.7,
        },
        fullWidth: {
            width: '100%',
        },
    });
