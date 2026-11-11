/**
 * @file index.ts
 * @description Centralized style & design token exports
 */
export { colors, darkTheme } from '@/styles/colors';
export type { Colors } from '@/styles/colors';

export { spacing } from '@/styles/spacing';
export type { Spacing } from '@/styles/spacing';

export { typography, fontFamily, fontWeightToFamily } from '@/styles/typography';
export type { Typography, FontFamily } from '@/styles/typography';

export { shadows } from '@/styles/shadows';
export type { Shadows } from '@/styles/shadows';

export { borderRadius } from '@/styles/borderRadius';
export type { BorderRadius } from '@/styles/borderRadius';

export { layout } from '@/styles/layout';
export type { Layout } from '@/styles/layout';

export { sizes } from '@/styles/sizes';
export type { Sizes } from '@/styles/sizes';

export { commonStyles, spacingStyles } from '@/styles/commonStyles';
export { AppThemeContext, useAppTheme } from '@/styles/themeContext';
export { theme } from '@/core/config/theme';
