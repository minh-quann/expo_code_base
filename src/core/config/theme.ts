/**
 * @file theme.ts
 * @description Combined theme object bundling design system tokens
 */
import { colors } from '@/styles/colors';
import { typography } from '@/styles/typography';
import { spacing } from '@/styles/spacing';
import { borderRadius } from '@/styles/borderRadius';
import { shadows } from '@/styles/shadows';

export const theme = {
    colors,
    typography,
    spacing,
    borderRadius,
    shadows,
} as const;

export type Theme = typeof theme;
