/**
 * @file typography.ts
 * @description Typography system using Google Sans Flex 120pt static weights
 */

/**
 * Google Sans Flex font family mapping.
 * Uses exact PostScript/filename without extension for Android & iOS parity.
 */
export const fontFamily = {
    thin: 'GoogleSansFlex120pt-Thin',
    extraLight: 'GoogleSansFlex120pt-ExtraLight',
    light: 'GoogleSansFlex120pt-Light',
    regular: 'GoogleSansFlex120pt-Regular',
    medium: 'GoogleSansFlex120pt-Medium',
    semiBold: 'GoogleSansFlex120pt-SemiBold',
    bold: 'GoogleSansFlex120pt-Bold',
    extraBold: 'GoogleSansFlex120pt-ExtraBold',
    black: 'GoogleSansFlex120pt-Black',
} as const;

export type FontFamily = typeof fontFamily;

/**
 * Maps React Native fontWeight values to the corresponding static Google Sans Flex file.
 */
export const fontWeightToFamily: Record<string, string> = {
    '100': fontFamily.thin,
    '200': fontFamily.extraLight,
    '300': fontFamily.light,
    '400': fontFamily.regular,
    normal: fontFamily.regular,
    '500': fontFamily.medium,
    '600': fontFamily.semiBold,
    '700': fontFamily.bold,
    bold: fontFamily.bold,
    '800': fontFamily.extraBold,
    '900': fontFamily.black,
};

export const typography = {
    fontFamily: {
        regular: fontFamily.regular,
        medium: fontFamily.medium,
        semiBold: fontFamily.semiBold,
        bold: fontFamily.bold,
        light: fontFamily.light,
    },
    fontSize: {
        xs: 12,
        sm: 14,
        base: 16,
        lg: 18,
        xl: 20,
        '2xl': 24,
        '3xl': 30,
        '4xl': 36,
        '5xl': 48,
    },
    fontWeight: {
        light: '300',
        regular: '400',
        medium: '500',
        semibold: '600',
        bold: '700',
    },
} as const;

export type Typography = typeof typography;
