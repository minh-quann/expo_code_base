import React, { useMemo } from 'react';
import { requireNativeViewManager } from 'expo-modules-core';
import { ViewStyle, StyleProp } from 'react-native';

const NativeCustomInlinePdfView = requireNativeViewManager('CustomInlinePdf');

export interface CustomInlinePdfSource {
    uri: string;
    cache?: boolean;
}

export interface CustomInlinePdfProps {
    source: CustomInlinePdfSource | string;
    maxScale?: number;
    style?: StyleProp<ViewStyle>;
    onLoadProgress?: (percent: number) => void;
    onLoadComplete?: (numberOfPages: number, path: string) => void;
    onError?: (error: Error | { message: string }) => void;
    onPageSingleTap?: () => void;
    trustAllCerts?: boolean;
    enableAnnotationRendering?: boolean;
    spacing?: number;
    fitPolicy?: number;
    renderActivityIndicator?: () => React.ReactNode;
}

export const CustomInlinePdf: React.FC<CustomInlinePdfProps> = ({
    source,
    maxScale = 5,
    style,
    onLoadProgress,
    onLoadComplete,
    onError,
    onPageSingleTap,
}) => {
    const sourceString = useMemo(() => {
        if (typeof source === 'string') {
            return source;
        }
        return source?.uri || '';
    }, [source]);

    return (
        <NativeCustomInlinePdfView
            style={style}
            source={sourceString}
            maxScale={maxScale}
            onLoadProgress={(event: { nativeEvent: { percent: number } }) => {
                // Support both normalized 0..1 float and 0..100 percentage
                const raw = event.nativeEvent.percent;
                const ratio = raw > 1 ? raw / 100 : raw;
                onLoadProgress?.(ratio);
            }}
            onLoadComplete={(event: { nativeEvent: { numberOfPages: number; path: string } }) => {
                onLoadComplete?.(event.nativeEvent.numberOfPages, event.nativeEvent.path);
            }}
            onError={(event: { nativeEvent: { message: string } }) => {
                onError?.(new Error(event.nativeEvent.message));
            }}
            onPageSingleTap={() => {
                onPageSingleTap?.();
            }}
        />
    );
};
