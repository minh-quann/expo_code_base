module.exports = function (api) {
    api.cache(true);

    const plugins = [
        [
            'module-resolver',
            {
                root: ['./src'],
                extensions: ['.ios.js', '.android.js', '.js', '.ts', '.tsx', '.json'],
                alias: {
                    '@': './src',
                    '@/app': './src/app',
                    '@/features': './src/features',
                    '@/shared': './src/shared',
                    '@/core': './src/core',
                    '@/assets': './src/assets',
                    '@/styles': './src/styles',
                    '@modules': './modules',
                },
            },
        ],
        'react-native-worklets-core/plugin',
        'react-native-reanimated/plugin', // Must be listed last
    ];

    return {
        presets: ['babel-preset-expo'],
        plugins,
    };
};
