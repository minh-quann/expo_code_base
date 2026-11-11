import React from 'react';
import { View, StyleSheet, ViewStyle, StyleProp } from 'react-native';
import Ionicons from 'react-native-vector-icons/Ionicons';
import { Text } from '@/shared/components/typography/Text';
import { Button } from '@/shared/components/buttons/Button';
import { spacing, typography } from '@/styles';
import { useAppTheme } from '@/styles/themeContext';
import { Colors } from '@/styles/colors';

export interface EmptyStateCardProps {
    icon?: React.ReactNode;
    message?: string;
    description?: string;
    buttonTitle?: string;
    onPress?: () => void;
    buttonStyle?: ViewStyle;
    buttonSize?: 'small' | 'medium' | 'large';
    style?: StyleProp<ViewStyle>;
    buttonIcon?: React.ReactNode | null;
}

export const EmptyStateCard: React.FC<EmptyStateCardProps> = ({
    message,
    description,
    buttonTitle,
    onPress,
    buttonStyle,
    buttonSize = 'medium',
    style,
    buttonIcon,
    icon,
}) => {
    const theme = useAppTheme();
    const styles = getStyles(theme);

    const resolvedIcon =
        buttonIcon !== undefined ? (
            buttonIcon || undefined
        ) : (
            <Ionicons name="add" size={16} color={theme.white} />
        );

    return (
        <View style={[styles.container, style]}>
            <View style={styles.iconContainer}>
                {icon !== undefined ? (
                    icon
                ) : (
                    <Ionicons name="file-tray-outline" size={64} color={theme.textTertiary} />
                )}
            </View>

            {message && <Text style={styles.title}>{message}</Text>}
            {description && <Text style={styles.description}>{description}</Text>}

            {buttonTitle && onPress && (
                <Button
                    title={buttonTitle}
                    onPress={onPress}
                    variant="primary"
                    size={buttonSize}
                    style={StyleSheet.flatten([styles.button, buttonStyle])}
                    renderLeftIcon={resolvedIcon}
                />
            )}
        </View>
    );
};

const getStyles = (theme: Colors) =>
    StyleSheet.create({
        container: {
            alignItems: 'center',
            justifyContent: 'center',
            paddingHorizontal: spacing.md,
        },
        iconContainer: {
            alignItems: 'center',
            justifyContent: 'center',
            marginBottom: spacing.md,
        },
        title: {
            fontSize: 16,
            fontWeight: typography.fontWeight.semibold,
            color: theme.textSecondary,
            textAlign: 'center',
            marginBottom: spacing.sm,
        },
        description: {
            fontSize: 14,
            color: theme.textSecondary || theme.text,
            textAlign: 'center',
            marginBottom: spacing.lg,
            fontFamily: typography.fontFamily.regular,
        },
        button: {
            minWidth: 140,
        },
    });
