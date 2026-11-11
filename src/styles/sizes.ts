/**
 * @file sizes.ts
 * @description Standardized UI dimension tokens
 */
export const sizes = {
    icon: {
        xs: 16,
        sm: 20,
        md: 24,
        lg: 32,
        xl: 36,
        '2xl': 48,
    },
    button: {
        sm: 32,
        md: 44,
        lg: 52,
        xl: 60,
    },
    input: {
        sm: 36,
        md: 44,
        lg: 52,
    },
    avatar: {
        xs: 24,
        sm: 32,
        md: 40,
        lg: 56,
        xl: 80,
        '2xl': 120,
    },
    badge: {
        sm: 16,
        md: 20,
        lg: 24,
    },
    header: {
        default: 56,
        large: 72,
    },
    tabBar: {
        ios: 88,
        android: 60,
    },
    indicator: 8,
} as const;

export type Sizes = typeof sizes;
