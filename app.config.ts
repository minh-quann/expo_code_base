import { ExpoConfig, ConfigContext } from 'expo/config';

export default ({ config }: ConfigContext): ExpoConfig => {
    const appId = process.env.APP_ID || 'com.minhquan.expocodebase';
    const appName = process.env.APP_NAME || 'ExpoCodeBase';

    return {
        ...config,
        name: appName,
        slug: 'expo-code-base',
        version: '1.0.0',
        orientation: 'portrait',
        scheme: 'expocodebase',
        userInterfaceStyle: 'automatic',
        ios: {
            ...config.ios,
            bundleIdentifier: appId,
            supportsTablet: true,
            infoPlist: {
                ...config.ios?.infoPlist,
                ITSAppUsesNonExemptEncryption: false,
            },
        },
        android: {
            ...config.android,
            package: appId,
        },
        plugins: [
            'expo-liquid-glass-native',
            [
                'expo-build-properties',
                {
                    ios: {
                        useFrameworks: 'static',
                    },
                },
            ],
        ],
    };
};
