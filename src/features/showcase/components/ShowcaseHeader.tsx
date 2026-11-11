/**
 * @file ShowcaseHeader.tsx
 * @description Shared translucent Glass header bar across all showcase screens with quick theme toggle.
 */
import React from 'react';
import { View, StyleSheet } from 'react-native';
import Ionicons from 'react-native-vector-icons/Ionicons';
import { Text, GlassCard, ToggleSwitch } from '@/shared/components';
import { useAppTheme } from '@/styles/themeContext';
import { borderRadius, spacing } from '@/styles';
import { Colors } from '@/styles/colors';
import { useSettingsStore } from '@/core/store/settingsStore';

export interface ShowcaseHeaderProps {
    badge: string;
    title: string;
    subtitle: string;
}

export const ShowcaseHeader: React.FC<ShowcaseHeaderProps> = ({ badge, title, subtitle }) => {
    const theme = useAppTheme();
    const styles = getStyles(theme);

    const isDarkMode = useSettingsStore(state => state.isDarkMode);
    const setDarkMode = useSettingsStore(state => state.setDarkMode);

    return (
        <GlassCard style={styles.container}>
            <View style={styles.topRow}>
                <View style={styles.badge}>
                    <Ionicons name="sparkles" size={12} color={theme.primary} />
                    <Text style={styles.badgeText}>{badge}</Text>
                </View>

                <View style={styles.themeToggleRow}>
                    <Ionicons
                        name={isDarkMode ? 'moon' : 'sunny'}
                        size={16}
                        color={isDarkMode ? theme.warning : theme.primary}
                    />
                    <ToggleSwitch
                        value={isDarkMode}
                        onValueChange={setDarkMode}
                        trackWidth={48}
                        trackHeight={24}
                        thumbWidth={20}
                        thumbHeight={18}
                    />
                </View>
            </View>

            <Text style={styles.title}>{title}</Text>
            <Text style={styles.subtitle}>{subtitle}</Text>
        </GlassCard>
    );
};

const getStyles = (theme: Colors) =>
    StyleSheet.create({
        container: {
            marginBottom: spacing.md,
        },
        topRow: {
            flexDirection: 'row',
            alignItems: 'center',
            justifyContent: 'space-between',
            marginBottom: spacing.sm,
        },
        badge: {
            flexDirection: 'row',
            alignItems: 'center',
            gap: 6,
            paddingHorizontal: 10,
            paddingVertical: 4,
            borderRadius: borderRadius.full,
            backgroundColor: theme.glass.buttonBg,
            borderWidth: 1,
            borderColor: theme.glass.buttonBorder,
        },
        badgeText: {
            fontSize: 12,
            fontWeight: '600',
            color: theme.primary,
        },
        themeToggleRow: {
            flexDirection: 'row',
            alignItems: 'center',
            gap: 8,
        },
        title: {
            fontSize: 22,
            fontWeight: '700',
            color: theme.text,
            marginBottom: 4,
        },
        subtitle: {
            fontSize: 13,
            fontWeight: '400',
            color: theme.textSecondary,
        },
    });
