const { getDefaultConfig } = require('expo/metro-config');
const path = require('path');

const config = getDefaultConfig(__dirname);

config.transformer.babelTransformerPath = require.resolve('react-native-svg-transformer');

config.resolver.assetExts = config.resolver.assetExts.filter(ext => ext !== 'svg');
config.resolver.sourceExts = [...config.resolver.sourceExts, 'svg', 'cjs', 'mjs'];
config.resolver.blockList = [
    /.*\.cxx\/.*/,
    /.*CMakeFiles\/.*/,
    /.*\.gradle\/.*/,
    /android\/build\/.*/,
    /ios\/build\/.*/,
];

config.watchFolders = [path.resolve(__dirname, 'node_modules')];

module.exports = config;
