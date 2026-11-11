/**
 * @file Text.tsx
 * @description Typography component that automatically maps React Native fontWeight
 *              values to Google Sans Flex static TTF weights.
 */
import React from 'react';
import { Text as RNText, TextProps, StyleSheet } from 'react-native';
import { fontFamily, fontWeightToFamily } from '@/styles/typography';

export type AppTextProps = TextProps;

const resolveFontFamily = (style?: TextProps['style']): string => {
    if (!style) return fontFamily.regular;

    const flatStyle = StyleSheet.flatten(style);
    if (!flatStyle) return fontFamily.regular;

    if (flatStyle.fontFamily) return flatStyle.fontFamily;

    const weight = flatStyle.fontWeight;
    if (weight && fontWeightToFamily[String(weight)]) {
        return fontWeightToFamily[String(weight)];
    }

    return fontFamily.regular;
};

export const Text: React.FC<AppTextProps> = ({ style, children, ...props }) => {
    const resolvedFamily = resolveFontFamily(style);

    return (
        <RNText
            {...props}
            style={[
                {
                    fontFamily: resolvedFamily,
                    includeFontPadding: false,
                    textAlignVertical: 'center',
                    paddingRight: 0.01,
                },
                style,
                { fontFamily: resolvedFamily, fontWeight: 'normal' },
            ]}
        >
            {typeof children === 'string' || typeof children === 'number'
                ? `${children}`
                : children}
        </RNText>
    );
};
