import React from 'react';
import { View, StyleSheet, ViewStyle, StyleProp } from 'react-native';
import { borderRadius, spacing } from '@/styles';
import { useAppTheme } from '@/styles/themeContext';
import { Colors } from '@/styles/colors';

export interface GlassCardProps {
    children: React.ReactNode;
    style?: StyleProp<ViewStyle>;
}

/**
 * Translucent glass-styled container consuming design system glass tokens.
 */
export const GlassCard: React.FC<GlassCardProps> = ({ children, style }) => {
    const theme = useAppTheme();
    const styles = getStyles(theme);

    return <View style={[styles.card, style]}>{children}</View>;
};

const getStyles = (theme: Colors) =>
    StyleSheet.create({
        card: {
            backgroundColor: theme.glass.surfaceBg,
            borderColor: theme.glass.surfaceBorder,
            borderWidth: 1,
            borderRadius: borderRadius.lg,
            padding: spacing.md,
        },
    });
