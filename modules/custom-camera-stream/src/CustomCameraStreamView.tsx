import React from 'react';
import { requireNativeViewManager } from 'expo-modules-core';
import { CustomCameraStreamProps, ErrorPayload, VideoDimensionsPayload } from './types';

interface NativeEventWrapper<T> {
    nativeEvent: T;
}

interface NativeStreamViewProps {
    url: string;
    isMuted?: boolean;
    resizeMode?: string;
    paused?: boolean;
    style?: CustomCameraStreamProps['style'];
    onConnected?: () => void;
    onDisconnected?: () => void;
    onError?: (event: NativeEventWrapper<ErrorPayload>) => void;
    onFirstFrameRendered?: () => void;
    onVideoDimensionsChanged?: (event: NativeEventWrapper<VideoDimensionsPayload>) => void;
}

const NativeCustomCameraStreamView: React.ComponentType<NativeStreamViewProps> =
    requireNativeViewManager('CustomCameraStream');

export const CustomCameraStreamView: React.FC<CustomCameraStreamProps> = ({
    url,
    isMuted = true,
    resizeMode = 'cover',
    paused = false,
    style,
    onConnected,
    onDisconnected,
    onError,
    onFirstFrameRendered,
    onVideoDimensionsChanged,
}) => {
    return (
        <NativeCustomCameraStreamView
            style={style}
            url={url}
            isMuted={isMuted}
            resizeMode={resizeMode}
            paused={paused}
            onConnected={() => {
                onConnected?.();
            }}
            onDisconnected={() => {
                onDisconnected?.();
            }}
            onError={(event: NativeEventWrapper<ErrorPayload>) => {
                onError?.(event.nativeEvent);
            }}
            onFirstFrameRendered={() => {
                onFirstFrameRendered?.();
            }}
            onVideoDimensionsChanged={(event: NativeEventWrapper<VideoDimensionsPayload>) => {
                onVideoDimensionsChanged?.(event.nativeEvent);
            }}
        />
    );
};
