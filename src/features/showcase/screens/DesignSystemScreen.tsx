/**
 * @file DesignSystemScreen.tsx
 * @description Showcase of Google Sans Flex 9 static font weights, semantic/scale color palettes,
 *              standardized buttons, custom text inputs, skeletons, and empty states.
 */
import React, { useState, useMemo } from 'react';
import { ScrollView, View, StyleSheet } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import {
    Text,
    TextInput,
    GlassCard,
    Button,
    Skeleton,
    EmptyStateCard,
} from '@/shared/components';
import { ShowcaseHeader } from '@/features/showcase/components/ShowcaseHeader';
import { ShaderBackdrop } from '@/features/showcase/components/ShaderBackdrop';
import type {
    ColorPaletteGroup,
    FontWeightSample,
} from '@/features/showcase/types/showcase.types';
import { useAppTheme } from '@/styles/themeContext';
import { fontFamily, borderRadius, spacing } from '@/styles';
import { Colors } from '@/styles/colors';

const FONT_WEIGHT_SAMPLES: ReadonlyArray<FontWeightSample> = [
    { weightLabel: 'Thin (100)', weightValue: '100', familyName: fontFamily.thin },
    { weightLabel: 'ExtraLight (200)', weightValue: '200', familyName: fontFamily.extraLight },
    { weightLabel: 'Light (300)', weightValue: '300', familyName: fontFamily.light },
    { weightLabel: 'Regular (400)', weightValue: '400', familyName: fontFamily.regular },
    { weightLabel: 'Medium (500)', weightValue: '500', familyName: fontFamily.medium },
    { weightLabel: 'SemiBold (600)', weightValue: '600', familyName: fontFamily.semiBold },
    { weightLabel: 'Bold (700)', weightValue: '700', familyName: fontFamily.bold },
    { weightLabel: 'ExtraBold (800)', weightValue: '800', familyName: fontFamily.extraBold },
    { weightLabel: 'Black (900)', weightValue: '900', familyName: fontFamily.black },
];

export const DesignSystemScreen: React.FC = () => {
    const insets = useSafeAreaInsets();
    const theme = useAppTheme();
    const styles = getStyles(theme);

    const [previewText, setPreviewText] = useState('Expo SDK 57 + Google Sans Flex 120pt');
    const [showSkeleton, setShowSkeleton] = useState(false);

    const paletteGroups: ReadonlyArray<ColorPaletteGroup> = useMemo(
        () => [
            {
                title: 'Brand & Semantic',
                swatches: [
                    { label: 'primary', hex: theme.primary },
                    { label: 'secondary', hex: theme.secondary },
                    { label: 'success', hex: theme.success },
                    { label: 'warning', hex: theme.warning },
                    { label: 'error', hex: theme.error },
                    { label: 'info', hex: theme.info },
                ],
            },
            {
                title: 'Extended Scales (500 Base)',
                swatches: [
                    { label: 'teal.500', hex: theme.teal[500] },
                    { label: 'cyan.500', hex: theme.cyan[500] },
                    { label: 'volcano.500', hex: theme.volcano[500] },
                    { label: 'magenta.500', hex: theme.magenta[500] },
                    { label: 'yellow.500', hex: theme.yellow[500] },
                    { label: 'brown.500', hex: theme.brown[500] },
                ],
            },
            {
                title: 'Surface & Neutrals',
                swatches: [
                    { label: 'background', hex: theme.background },
                    { label: 'bgPrimary', hex: theme.backgroundPrimary },
                    { label: 'bgSecondary', hex: theme.backgroundSecondary },
                    { label: 'border', hex: theme.border },
                    { label: 'gray.500', hex: theme.gray[500] },
                    { label: 'gray.900', hex: theme.gray[900] },
                ],
            },
        ],
        [theme]
    );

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
                    badge="Design Tokens"
                    title="Design System & Type"
                    subtitle="Google Sans Flex typography, theme color tokens, and reusable UI primitives"
                />

                {/* Typography Section */}
                <GlassCard style={styles.sectionCard}>
                    <Text style={styles.sectionTitle}>Google Sans Flex Typography</Text>
                    <Text style={styles.sectionHint}>
                        Mapped automatically from fontWeight to static TTF weights without lineHeight.
                    </Text>

                    <TextInput
                        value={previewText}
                        onChangeText={setPreviewText}
                        placeholder="Type custom typography preview..."
                        placeholderTextColor={theme.textTertiary}
                        style={styles.input}
                    />

                    <View style={styles.fontList}>
                        {FONT_WEIGHT_SAMPLES.map(sample => (
                            <View key={sample.weightValue} style={styles.fontRow}>
                                <Text style={styles.fontMeta}>{sample.weightLabel}</Text>
                                <Text
                                    style={[
                                        styles.fontSample,
                                        { fontWeight: sample.weightValue },
                                    ]}
                                    numberOfLines={1}
                                >
                                    {previewText || sample.familyName}
                                </Text>
                            </View>
                        ))}
                    </View>
                </GlassCard>

                {/* Color Palette */}
                <GlassCard style={styles.sectionCard}>
                    <Text style={styles.sectionTitle}>
                        Color System ({theme.isDark ? 'Dark Theme' : 'Light Theme'})
                    </Text>

                    {paletteGroups.map(group => (
                        <View key={group.title} style={styles.paletteGroup}>
                            <Text style={styles.groupTitle}>{group.title}</Text>
                            <View style={styles.swatchGrid}>
                                {group.swatches.map(swatch => (
                                    <View key={swatch.label} style={styles.swatchItem}>
                                        <View
                                            style={[
                                                styles.swatchBox,
                                                { backgroundColor: swatch.hex },
                                            ]}
                                        />
                                        <Text style={styles.swatchLabel} numberOfLines={1}>
                                            {swatch.label}
                                        </Text>
                                        <Text style={styles.swatchHex} numberOfLines={1}>
                                            {swatch.hex}
                                        </Text>
                                    </View>
                                ))}
                            </View>
                        </View>
                    ))}
                </GlassCard>

                {/* Buttons */}
                <GlassCard style={styles.sectionCard}>
                    <Text style={styles.sectionTitle}>Standardized Buttons</Text>
                    <View style={styles.buttonStack}>
                        <Button
                            title="Primary Full Width"
                            iconLeft="rocket-outline"
                            fullWidth
                            onPress={() => setShowSkeleton(prev => !prev)}
                        />
                        <Button
                            title="Outline Action"
                            variant="outline"
                            iconRight="arrow-forward"
                            fullWidth
                            onPress={() => setShowSkeleton(prev => !prev)}
                        />
                        <View style={styles.buttonRow}>
                            <Button
                                title="Ghost Small"
                                variant="ghost"
                                size="small"
                                onPress={() => setShowSkeleton(false)}
                            />
                            <Button
                                title="Loading"
                                size="small"
                                loading
                                onPress={() => undefined}
                            />
                            <Button
                                title="Disabled"
                                size="small"
                                disabled
                                onPress={() => undefined}
                            />
                        </View>
                    </View>
                </GlassCard>

                {/* Skeleton & Empty State */}
                <GlassCard style={styles.sectionCard}>
                    <View style={styles.rowBetween}>
                        <Text style={styles.sectionTitle}>Skeleton & Empty State</Text>
                        <Button
                            title={showSkeleton ? 'Show Empty' : 'Show Skeleton'}
                            variant="text"
                            size="small"
                            onPress={() => setShowSkeleton(prev => !prev)}
                        />
                    </View>

                    {showSkeleton ? (
                        <View style={styles.skeletonStack}>
                            <Skeleton width="45%" height={18} />
                            <Skeleton width="100%" height={14} />
                            <Skeleton width="82%" height={14} />
                            <Skeleton width="100%" height={44} borderRadius={12} />
                        </View>
                    ) : (
                        <EmptyStateCard
                            message="Clean Reusable Foundation"
                            description="Toggle above to inspect the LinearGradient shimmer skeleton component."
                            buttonTitle="Preview Skeleton"
                            buttonSize="small"
                            onPress={() => setShowSkeleton(true)}
                        />
                    )}
                </GlassCard>
            </ScrollView>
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
        sectionHint: {
            fontSize: 12,
            color: theme.textSecondary,
            marginBottom: spacing.sm,
        },
        input: {
            backgroundColor: theme.glass.inputBg,
            borderColor: theme.glass.inputBorder,
            borderWidth: 1,
            borderRadius: borderRadius.md,
            paddingHorizontal: 12,
            paddingVertical: 10,
            color: theme.text,
            fontSize: 14,
            fontWeight: '500',
            marginBottom: spacing.sm,
        },
        fontList: {
            gap: 8,
        },
        fontRow: {
            paddingVertical: 4,
            borderBottomWidth: StyleSheet.hairlineWidth,
            borderBottomColor: theme.border,
        },
        fontMeta: {
            fontSize: 11,
            fontWeight: '500',
            color: theme.textSecondary,
            marginBottom: 2,
        },
        fontSample: {
            fontSize: 16,
            color: theme.text,
        },
        paletteGroup: {
            marginTop: spacing.sm,
        },
        groupTitle: {
            fontSize: 13,
            fontWeight: '600',
            color: theme.textSecondary,
            marginBottom: 8,
        },
        swatchGrid: {
            flexDirection: 'row',
            flexWrap: 'wrap',
            gap: 10,
        },
        swatchItem: {
            width: '30%',
            alignItems: 'flex-start',
        },
        swatchBox: {
            width: '100%',
            height: 36,
            borderRadius: borderRadius.sm,
            borderWidth: 1,
            borderColor: theme.border,
            marginBottom: 4,
        },
        swatchLabel: {
            fontSize: 11,
            fontWeight: '600',
            color: theme.text,
        },
        swatchHex: {
            fontSize: 10,
            color: theme.textSecondary,
        },
        buttonStack: {
            gap: spacing.sm,
            marginTop: spacing.sm,
        },
        buttonRow: {
            flexDirection: 'row',
            flexWrap: 'wrap',
            gap: spacing.sm,
            alignItems: 'center',
        },
        rowBetween: {
            flexDirection: 'row',
            alignItems: 'center',
            justifyContent: 'space-between',
            marginBottom: spacing.xs,
        },
        skeletonStack: {
            gap: 10,
            paddingVertical: spacing.sm,
        },
    });
