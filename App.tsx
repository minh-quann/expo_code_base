/**
 * @file App.tsx
 * @description Root application shell wiring GestureHandler, SafeArea, React Query,
 *              Dynamic Light/Dark theme context, NavigationContainer, and WaterdropToast.
 */
import React, { useMemo, useRef, useEffect } from 'react';
import { StatusBar, StyleSheet } from 'react-native';
import { NavigationContainer } from '@react-navigation/native';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { GestureHandlerRootView } from 'react-native-gesture-handler';
import { SafeAreaProvider } from 'react-native-safe-area-context';
import { AppNavigator } from '@/app/navigation/AppNavigator';
import {
    WaterdropToast,
    waterdropToast,
    type WaterdropToastRef,
} from '@/shared/components/toast/WaterdropToast';
import { AppThemeContext } from '@/styles/themeContext';
import { colors, darkTheme } from '@/styles/colors';
import { useSettingsStore } from '@/core/store/settingsStore';

const queryClient = new QueryClient({
    defaultOptions: {
        queries: {
            retry: 1,
            staleTime: 60_000,
        },
    },
});

export function App(): React.JSX.Element {
    const isDarkMode = useSettingsStore(state => state.isDarkMode);
    const activeTheme = useMemo(() => (isDarkMode ? darkTheme : colors), [isDarkMode]);
    const toastRef = useRef<WaterdropToastRef>(null);

    useEffect(() => {
        waterdropToast.setRef(toastRef.current);
        return () => {
            waterdropToast.setRef(null);
        };
    }, []);

    return (
        <GestureHandlerRootView style={styles.root}>
            <SafeAreaProvider>
                <QueryClientProvider client={queryClient}>
                    <AppThemeContext.Provider value={activeTheme}>
                        <StatusBar
                            translucent
                            backgroundColor="transparent"
                            barStyle={isDarkMode ? 'light-content' : 'dark-content'}
                        />
                        <NavigationContainer>
                            <AppNavigator />
                        </NavigationContainer>
                        <WaterdropToast ref={toastRef} />
                    </AppThemeContext.Provider>
                </QueryClientProvider>
            </SafeAreaProvider>
        </GestureHandlerRootView>
    );
}

const styles = StyleSheet.create({
    root: {
        flex: 1,
    },
});

export default App;
