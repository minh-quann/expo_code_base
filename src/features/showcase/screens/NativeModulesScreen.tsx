/**
 * @file NativeModulesScreen.tsx
 * @description Live native telemetry tester (DeviceInfo, Crypto, NetInfo, Orientation, FS)
 *              and searchable catalog covering all 21 custom Expo native modules.
 */
import React, { useState, useEffect, useMemo, useCallback } from 'react';
import { ScrollView, View, TouchableOpacity, StyleSheet } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import Ionicons from 'react-native-vector-icons/Ionicons';
import DeviceInfo from '@modules/custom-device-info/src';
import CustomCrypto from '@modules/custom-crypto/src';
import { fetch as fetchNetInfo, addEventListener as addNetInfoListener } from '@modules/custom-netinfo/src';
import CustomOrientation from '@modules/custom-orientation/src';
import { DocumentDirectoryPath, CachesDirectoryPath } from '@modules/custom-fs/src';
import { Text, TextInput, GlassCard, Button, EmptyStateCard, Toast } from '@/shared/components';
import { ShowcaseHeader } from '@/features/showcase/components/ShowcaseHeader';
import { ShaderBackdrop } from '@/features/showcase/components/ShaderBackdrop';
import {
    MODULE_CATEGORY_FILTERS,
    NATIVE_MODULES_CATALOG,
} from '@/features/showcase/data/nativeModulesCatalog';
import type {
    DeviceTelemetrySnapshot,
    ModuleCategory,
    NetworkSnapshot,
} from '@/features/showcase/types/showcase.types';
import { useAppTheme } from '@/styles/themeContext';
import { borderRadius, spacing } from '@/styles';
import { Colors } from '@/styles/colors';

export const NativeModulesScreen: React.FC = () => {
    const insets = useSafeAreaInsets();
    const theme = useAppTheme();
    const styles = getStyles(theme);

    const [searchQuery, setSearchQuery] = useState('');
    const [selectedCategory, setSelectedCategory] = useState<ModuleCategory>('all');
    const [expandedId, setExpandedId] = useState<string | null>(null);

    const [cryptoInput, setCryptoInput] = useState('expo_code_base_payload');
    const [cryptoOutput, setCryptoOutput] = useState('');
    const [orientationLabel, setOrientationLabel] = useState<string>('PORTRAIT');
    const [telemetry, setTelemetry] = useState<DeviceTelemetrySnapshot | null>(null);
    const [network, setNetwork] = useState<NetworkSnapshot | null>(null);

    useEffect(() => {
        let isMounted = true;

        const loadDiagnostics = async (): Promise<void> => {
            try {
                const [totalMemBytes, emulatorFlag, uniqueId, netState] = await Promise.all([
                    DeviceInfo.getTotalMemory().catch(() => 0),
                    DeviceInfo.isEmulator().catch(() => false),
                    DeviceInfo.getUniqueId().catch(() => 'unavailable'),
                    fetchNetInfo().catch(() => ({
                        type: 'unknown',
                        isConnected: false,
                        isInternetReachable: null,
                        isWifiEnabled: false,
                    })),
                ]);

                if (!isMounted) return;

                setTelemetry({
                    version: DeviceInfo.getVersion(),
                    buildNumber: DeviceInfo.getBuildNumber(),
                    bundleId: DeviceInfo.getBundleId() || 'unlinked',
                    brand: DeviceInfo.getBrand(),
                    model: DeviceInfo.getModel(),
                    systemName: DeviceInfo.getSystemName() || 'OS',
                    systemVersion: DeviceInfo.getSystemVersion() || '-',
                    totalMemoryMb: totalMemBytes > 0 ? Math.round(totalMemBytes / (1024 * 1024)) : 0,
                    isEmulator: emulatorFlag,
                    uniqueId,
                });

                setNetwork({
                    type: netState.type,
                    isConnected: netState.isConnected,
                    isInternetReachable: netState.isInternetReachable,
                    isWifiEnabled: netState.isWifiEnabled,
                });

                setOrientationLabel(CustomOrientation.getOrientation());
            } catch (_err) {
                // Keep UI resilient even if running before native prebuild
            }
        };

        void loadDiagnostics();

        const unsubscribeNet = addNetInfoListener(state => {
            if (!isMounted) return;
            setNetwork({
                type: state.type,
                isConnected: state.isConnected,
                isInternetReachable: state.isInternetReachable,
                isWifiEnabled: state.isWifiEnabled,
            });
        });

        return () => {
            isMounted = false;
            unsubscribeNet.remove();
        };
    }, []);

    const computeDigest = useCallback(() => {
        const digest = CustomCrypto.sha256(cryptoInput);
        if (digest) {
            setCryptoOutput(digest);
            Toast.show({
                type: 'success',
                text1: 'Native SHA-256 Computed',
                text2: `${digest.slice(0, 24)}...`,
            });
        } else {
            setCryptoOutput('Native module unavailable (run expo prebuild & dev build)');
            Toast.show({
                type: 'info',
                text1: 'JS Runtime Fallback',
                text2: 'Compile dev client with expo prebuild to execute native crypto.',
            });
        }
    }, [cryptoInput]);

    const filteredModules = useMemo(() => {
        const keyword = searchQuery.trim().toLowerCase();
        return NATIVE_MODULES_CATALOG.filter(item => {
            const matchesCategory =
                selectedCategory === 'all' || item.category === selectedCategory;
            if (!matchesCategory) return false;
            if (!keyword) return true;
            return (
                item.name.toLowerCase().includes(keyword) ||
                item.directory.toLowerCase().includes(keyword) ||
                item.nativeEngine.toLowerCase().includes(keyword) ||
                item.summary.toLowerCase().includes(keyword)
            );
        });
    }, [searchQuery, selectedCategory]);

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
                    badge="21 Custom Modules"
                    title="Native Modules Hub"
                    subtitle="Live native diagnostics + searchable architecture catalog (Android Kotlin & iOS Swift)"
                />

                {/* Live Diagnostics Panel */}
                <GlassCard style={styles.sectionCard}>
                    <Text style={styles.sectionTitle}>Live Native Diagnostics</Text>
                    <View style={styles.diagGrid}>
                        <View style={styles.diagRow}>
                            <Text style={styles.diagKey}>Device / OS</Text>
                            <Text style={styles.diagVal}>
                                {telemetry
                                    ? `${telemetry.brand} ${telemetry.model} (${telemetry.systemName} ${telemetry.systemVersion})`
                                    : 'Loading...'}
                            </Text>
                        </View>
                        <View style={styles.diagRow}>
                            <Text style={styles.diagKey}>App / RAM</Text>
                            <Text style={styles.diagVal}>
                                {telemetry
                                    ? `v${telemetry.version} (${telemetry.buildNumber}) | ${telemetry.totalMemoryMb} MB`
                                    : '-'}
                            </Text>
                        </View>
                        <View style={styles.diagRow}>
                            <Text style={styles.diagKey}>CustomNetInfo</Text>
                            <Text style={styles.diagVal}>
                                {network
                                    ? `${network.type.toUpperCase()} (${network.isConnected ? 'Online' : 'Offline'})`
                                    : 'Checking...'}
                            </Text>
                        </View>
                        <View style={styles.diagRow}>
                            <Text style={styles.diagKey}>Orientation</Text>
                            <Text style={styles.diagVal}>{orientationLabel}</Text>
                        </View>
                        <View style={styles.diagRow}>
                            <Text style={styles.diagKey}>FS Docs / Cache</Text>
                            <Text style={styles.diagVal} numberOfLines={1}>
                                {DocumentDirectoryPath || CachesDirectoryPath || 'Awaiting native build'}
                            </Text>
                        </View>
                    </View>

                    <View style={styles.cryptoBox}>
                        <Text style={styles.groupTitle}>CustomCrypto (SHA-256) Tester</Text>
                        <TextInput
                            value={cryptoInput}
                            onChangeText={setCryptoInput}
                            placeholder="Plaintext payload..."
                            placeholderTextColor={theme.textTertiary}
                            style={styles.input}
                        />
                        <Button
                            title="Run Native SHA-256"
                            size="small"
                            iconLeft="key-outline"
                            onPress={computeDigest}
                        />
                        {cryptoOutput.length > 0 && (
                            <Text style={styles.cryptoHash} selectable>
                                {cryptoOutput}
                            </Text>
                        )}
                    </View>
                </GlassCard>

                {/* Module Catalog Filter */}
                <GlassCard style={styles.sectionCard}>
                    <Text style={styles.sectionTitle}>Module Catalog</Text>
                    <TextInput
                        value={searchQuery}
                        onChangeText={setSearchQuery}
                        placeholder="Search by module, WebRTC, BLE, Skia, PDF..."
                        placeholderTextColor={theme.textTertiary}
                        style={styles.input}
                    />
                    <ScrollView
                        horizontal
                        showsHorizontalScrollIndicator={false}
                        contentContainerStyle={styles.filterRow}
                    >
                        {MODULE_CATEGORY_FILTERS.map(filter => {
                            const active = selectedCategory === filter.key;
                            return (
                                <TouchableOpacity
                                    key={filter.key}
                                    onPress={() => setSelectedCategory(filter.key)}
                                    style={[
                                        styles.filterChip,
                                        active && {
                                            backgroundColor: theme.primary,
                                            borderColor: theme.primary,
                                        },
                                    ]}
                                >
                                    <Text
                                        style={[
                                            styles.filterChipText,
                                            active && { color: theme.white },
                                        ]}
                                    >
                                        {filter.label}
                                    </Text>
                                </TouchableOpacity>
                            );
                        })}
                    </ScrollView>
                </GlassCard>

                {/* Module Cards */}
                {filteredModules.length === 0 ? (
                    <EmptyStateCard
                        message="No Matching Modules"
                        description="Try clearing your search query or switching category filters."
                        buttonTitle="Reset Filters"
                        buttonSize="small"
                        onPress={() => {
                            setSearchQuery('');
                            setSelectedCategory('all');
                        }}
                    />
                ) : (
                    filteredModules.map(item => {
                        const isExpanded = expandedId === item.id;
                        return (
                            <TouchableOpacity
                                key={item.id}
                                activeOpacity={0.85}
                                onPress={() =>
                                    setExpandedId(prev => (prev === item.id ? null : item.id))
                                }
                            >
                                <GlassCard style={styles.moduleCard}>
                                    <View style={styles.moduleHeader}>
                                        <View style={styles.moduleTitleCol}>
                                            <Text style={styles.moduleName}>{item.name}</Text>
                                            <Text style={styles.modulePath}>{item.directory}</Text>
                                        </View>
                                        <View style={styles.platformRow}>
                                            {item.platforms.map(plat => (
                                                <View key={plat} style={styles.platformBadge}>
                                                    <Text style={styles.platformText}>{plat}</Text>
                                                </View>
                                            ))}
                                            <Ionicons
                                                name={isExpanded ? 'chevron-up' : 'chevron-down'}
                                                size={16}
                                                color={theme.textSecondary}
                                            />
                                        </View>
                                    </View>

                                    <Text style={styles.moduleSummary}>{item.summary}</Text>

                                    {isExpanded && (
                                        <View style={styles.expandedBlock}>
                                            <Text style={styles.engineText}>
                                                Engine: {item.nativeEngine}
                                            </Text>
                                            <View style={styles.apiChips}>
                                                {item.keyApis.map(api => (
                                                    <View key={api} style={styles.apiPill}>
                                                        <Text style={styles.apiText}>{api}</Text>
                                                    </View>
                                                ))}
                                            </View>
                                        </View>
                                    )}
                                </GlassCard>
                            </TouchableOpacity>
                        );
                    })
                )}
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
            marginBottom: spacing.xs,
        },
        groupTitle: {
            fontSize: 13,
            fontWeight: '600',
            color: theme.text,
            marginBottom: spacing.xs,
        },
        diagGrid: {
            gap: 6,
            marginBottom: spacing.sm,
        },
        diagRow: {
            flexDirection: 'row',
            justifyContent: 'space-between',
            alignItems: 'center',
            gap: 12,
        },
        diagKey: {
            fontSize: 12,
            fontWeight: '600',
            color: theme.textSecondary,
        },
        diagVal: {
            flex: 1,
            textAlign: 'right',
            fontSize: 12,
            fontWeight: '500',
            color: theme.text,
        },
        cryptoBox: {
            marginTop: spacing.xs,
            paddingTop: spacing.sm,
            borderTopWidth: StyleSheet.hairlineWidth,
            borderTopColor: theme.border,
            gap: spacing.xs,
        },
        input: {
            backgroundColor: theme.glass.inputBg,
            borderColor: theme.glass.inputBorder,
            borderWidth: 1,
            borderRadius: borderRadius.md,
            paddingHorizontal: 12,
            paddingVertical: 10,
            color: theme.text,
            fontSize: 13,
            marginBottom: spacing.xs,
        },
        cryptoHash: {
            fontSize: 11,
            color: theme.primary,
            marginTop: 4,
        },
        filterRow: {
            gap: 8,
            paddingTop: 4,
        },
        filterChip: {
            paddingHorizontal: 12,
            paddingVertical: 6,
            borderRadius: borderRadius.full,
            backgroundColor: theme.glass.buttonBg,
            borderWidth: 1,
            borderColor: theme.glass.buttonBorder,
        },
        filterChipText: {
            fontSize: 12,
            fontWeight: '600',
            color: theme.text,
        },
        moduleCard: {
            marginBottom: spacing.sm,
        },
        moduleHeader: {
            flexDirection: 'row',
            justifyContent: 'space-between',
            alignItems: 'flex-start',
            marginBottom: 6,
            gap: 8,
        },
        moduleTitleCol: {
            flex: 1,
        },
        moduleName: {
            fontSize: 15,
            fontWeight: '700',
            color: theme.text,
        },
        modulePath: {
            fontSize: 11,
            color: theme.primary,
        },
        platformRow: {
            flexDirection: 'row',
            alignItems: 'center',
            gap: 4,
        },
        platformBadge: {
            paddingHorizontal: 6,
            paddingVertical: 2,
            borderRadius: borderRadius.sm,
            backgroundColor: theme.glass.buttonBg,
            borderWidth: 1,
            borderColor: theme.glass.buttonBorder,
        },
        platformText: {
            fontSize: 10,
            fontWeight: '600',
            color: theme.textSecondary,
        },
        moduleSummary: {
            fontSize: 12,
            color: theme.textSecondary,
        },
        expandedBlock: {
            marginTop: spacing.sm,
            paddingTop: spacing.xs,
            borderTopWidth: StyleSheet.hairlineWidth,
            borderTopColor: theme.border,
            gap: 6,
        },
        engineText: {
            fontSize: 11,
            fontWeight: '600',
            color: theme.text,
        },
        apiChips: {
            flexDirection: 'row',
            flexWrap: 'wrap',
            gap: 6,
        },
        apiPill: {
            paddingHorizontal: 8,
            paddingVertical: 3,
            borderRadius: borderRadius.sm,
            backgroundColor: theme.backgroundSubtle,
            borderWidth: 1,
            borderColor: theme.border,
        },
        apiText: {
            fontSize: 11,
            fontWeight: '500',
            color: theme.primary,
        },
    });
