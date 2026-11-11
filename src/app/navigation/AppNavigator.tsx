/**
 * @file AppNavigator.tsx
 * @description Root bottom-tab navigator featuring a floating Glass pill tab bar with Ionicons.
 */
import React from 'react';
import { View, TouchableOpacity, StyleSheet } from 'react-native';
import {
    createBottomTabNavigator,
    type BottomTabBarProps,
} from '@react-navigation/bottom-tabs';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import Ionicons from 'react-native-vector-icons/Ionicons';
import { Text } from '@/shared/components';
import { LiquidGlassScreen } from '@/features/showcase/screens/LiquidGlassScreen';
import { DesignSystemScreen } from '@/features/showcase/screens/DesignSystemScreen';
import { NativeModulesScreen } from '@/features/showcase/screens/NativeModulesScreen';
import { useAppTheme } from '@/styles/themeContext';
import { borderRadius, shadows, spacing } from '@/styles';
import { haptics } from '@/shared/utils/haptics';

export type RootTabParamList = {
    LiquidGlass: undefined;
    DesignSystem: undefined;
    NativeModules: undefined;
};

const Tab = createBottomTabNavigator<RootTabParamList>();

type IoniconName = React.ComponentProps<typeof Ionicons>['name'];

interface TabMetaConfig {
    label: string;
    activeIcon: IoniconName;
    inactiveIcon: IoniconName;
}

const TAB_META: Record<keyof RootTabParamList, TabMetaConfig> = {
    LiquidGlass: {
        label: 'Liquid Glass',
        activeIcon: 'sparkles',
        inactiveIcon: 'sparkles-outline',
    },
    DesignSystem: {
        label: 'Design System',
        activeIcon: 'color-palette',
        inactiveIcon: 'color-palette-outline',
    },
    NativeModules: {
        label: 'Modules (21)',
        activeIcon: 'hardware-chip',
        inactiveIcon: 'hardware-chip-outline',
    },
};

const GlassTabBar: React.FC<BottomTabBarProps> = ({ state, navigation }) => {
    const insets = useSafeAreaInsets();
    const theme = useAppTheme();

    return (
        <View
            pointerEvents="box-none"
            style={[styles.barHost, { bottom: Math.max(insets.bottom, 12) }]}
        >
            <View
                style={[
                    styles.pillBar,
                    {
                        backgroundColor: theme.glass.surfaceBg,
                        borderColor: theme.glass.surfaceBorder,
                    },
                ]}
            >
                {state.routes.map((route, index) => {
                    const routeName = route.name as keyof RootTabParamList;
                    const meta = TAB_META[routeName];
                    const isFocused = state.index === index;

                    const onPress = (): void => {
                        haptics.light();
                        const event = navigation.emit({
                            type: 'tabPress',
                            target: route.key,
                            canPreventDefault: true,
                        });
                        if (!isFocused && !event.defaultPrevented) {
                            navigation.navigate(route.name);
                        }
                    };

                    return (
                        <TouchableOpacity
                            key={route.key}
                            onPress={onPress}
                            activeOpacity={0.8}
                            accessibilityRole="button"
                            accessibilityState={{ selected: isFocused }}
                            style={[
                                styles.tabItem,
                                isFocused && {
                                    backgroundColor: theme.glass.buttonBg,
                                    borderColor: theme.glass.buttonBorder,
                                },
                            ]}
                        >
                            <Ionicons
                                name={isFocused ? meta.activeIcon : meta.inactiveIcon}
                                size={20}
                                color={isFocused ? theme.primary : theme.textSecondary}
                            />
                            <Text
                                numberOfLines={1}
                                style={[
                                    styles.tabLabel,
                                    {
                                        color: isFocused ? theme.primary : theme.textSecondary,
                                        fontWeight: isFocused ? '700' : '500',
                                    },
                                ]}
                            >
                                {meta.label}
                            </Text>
                        </TouchableOpacity>
                    );
                })}
            </View>
        </View>
    );
};

export const AppNavigator: React.FC = () => {
    return (
        <Tab.Navigator
            initialRouteName="LiquidGlass"
            tabBar={props => <GlassTabBar {...props} />}
            screenOptions={{
                headerShown: false,
            }}
        >
            <Tab.Screen name="LiquidGlass" component={LiquidGlassScreen} />
            <Tab.Screen name="DesignSystem" component={DesignSystemScreen} />
            <Tab.Screen name="NativeModules" component={NativeModulesScreen} />
        </Tab.Navigator>
    );
};

const styles = StyleSheet.create({
    barHost: {
        position: 'absolute',
        left: spacing.md,
        right: spacing.md,
        alignItems: 'center',
    },
    pillBar: {
        flexDirection: 'row',
        alignItems: 'center',
        borderWidth: 1,
        borderRadius: borderRadius.full,
        padding: 6,
        width: '100%',
        ...shadows.lg,
    },
    tabItem: {
        flex: 1,
        flexDirection: 'row',
        alignItems: 'center',
        justifyContent: 'center',
        gap: 6,
        paddingVertical: 10,
        paddingHorizontal: 8,
        borderRadius: borderRadius.full,
        borderWidth: 1,
        borderColor: 'transparent',
    },
    tabLabel: {
        fontSize: 12,
    },
});
