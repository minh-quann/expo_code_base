// ESLint 9 flat configuration
module.exports = [
    {
        ignores: [
            '**/node_modules/**',
            'vendor/**',
            'build/**',
            'dist/**',
            '*.log',
            'android/**',
            'ios/**',
            '**/Pods/**',
            'babel.config.js',
            'metro.config.js',
            'eslint.config.js',
            '.prettierrc.js',
            'coverage/**',
            '.expo/**',
            'package-lock.json',
        ],
    },
    {
        files: ['**/*.{js,jsx,ts,tsx}'],
        languageOptions: {
            ecmaVersion: 'latest',
            sourceType: 'module',
            parser: require('@typescript-eslint/parser'),
            parserOptions: {
                ecmaFeatures: {
                    jsx: true,
                },
                project: null,
            },
        },
        plugins: {
            '@typescript-eslint': require('@typescript-eslint/eslint-plugin'),
            'react-hooks': require('eslint-plugin-react-hooks'),
        },
        rules: {
            'no-unused-vars': 'off',
            '@typescript-eslint/no-unused-vars': [
                'warn',
                {
                    argsIgnorePattern: '^_',
                    varsIgnorePattern: '^_',
                    caughtErrorsIgnorePattern: '^_',
                },
            ],
            '@typescript-eslint/no-explicit-any': 'error',
            'no-console': 'off',
            'react-hooks/rules-of-hooks': 'error',
            'react-hooks/exhaustive-deps': 'warn',
        },
    },
];
