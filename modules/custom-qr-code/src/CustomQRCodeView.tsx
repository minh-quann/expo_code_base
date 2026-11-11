import React, { forwardRef, useImperativeHandle, useMemo, useEffect } from 'react';
import { requireNativeViewManager, requireNativeModule } from 'expo-modules-core';
import { ViewStyle, StyleProp, Image, ImageSourcePropType, View } from 'react-native';

const NativeQRCodeView = requireNativeViewManager('CustomQRCodeModule');
const CustomQRCodeNativeModule = requireNativeModule('CustomQRCodeModule');

export interface QRCodeOptions {
    size?: number;
    color?: string;
    backgroundColor?: string;
    ecl?: 'L' | 'M' | 'Q' | 'H';
    logoUri?: string | null;
    logoSize?: number;
    logoBackgroundColor?: string;
    logoBorderRadius?: number;
    logoMargin?: number;
}

export interface CustomQRCodeProps {
    value: string;
    size?: number;
    color?: string;
    backgroundColor?: string;
    ecl?: 'L' | 'M' | 'Q' | 'H';
    logo?: ImageSourcePropType | string;
    logoSize?: number;
    logoBackgroundColor?: string;
    logoBorderRadius?: number;
    logoMargin?: number;
    style?: StyleProp<ViewStyle>;
    getRef?: (ref: QRCodeRef | null) => void;
}

export interface QRCodeRef {
    toDataURL: (callback: (dataURL: string) => void) => void;
    toDataURLAsync: () => Promise<string>;
    saveToFile: (fileName: string) => Promise<string>;
}

export const CustomQRCodeView = forwardRef<QRCodeRef, CustomQRCodeProps>((props, ref) => {
    const {
        value,
        size = 200,
        color = '#000000',
        backgroundColor = '#FFFFFF',
        ecl = 'H',
        logo,
        logoSize = 42,
        logoBackgroundColor = '#FFFFFF',
        logoBorderRadius = 8,
        logoMargin = 2,
        style,
        getRef,
    } = props;

    const logoUri = useMemo(() => {
        if (!logo) return null;
        if (typeof logo === 'string') return logo;
        const resolved = Image.resolveAssetSource(logo);
        return resolved?.uri || null;
    }, [logo]);

    const nativeOptions: QRCodeOptions = useMemo(
        () => ({
            size,
            color,
            backgroundColor,
            ecl,
            logoUri,
            logoSize,
            logoBackgroundColor,
            logoBorderRadius,
            logoMargin,
        }),
        [
            size,
            color,
            backgroundColor,
            ecl,
            logoUri,
            logoSize,
            logoBackgroundColor,
            logoBorderRadius,
            logoMargin,
        ]
    );

    const qrRef = useMemo<QRCodeRef>(
        () => ({
            toDataURL: (callback: (dataURL: string) => void) => {
                CustomQRCodeNativeModule.generateBase64(value, nativeOptions)
                    .then((base64: string) => callback(base64))
                    .catch((err: Error) => {
                        console.error('[CustomQRCode] generateBase64 error:', err);
                        callback('');
                    });
            },
            toDataURLAsync: () => CustomQRCodeNativeModule.generateBase64(value, nativeOptions),
            saveToFile: (fileName: string) =>
                CustomQRCodeNativeModule.saveToFile(value, fileName, nativeOptions),
        }),
        [value, nativeOptions]
    );

    useImperativeHandle(ref, () => qrRef, [qrRef]);

    useEffect(() => {
        if (getRef) {
            getRef(qrRef);
        }
    }, [getRef, qrRef]);

    const logoTotalSize = logoSize + logoMargin * 2;
    const logoOffset = (size - logoTotalSize) / 2;

    return (
        <View style={[{ width: size, height: size, position: 'relative' }, style]}>
            {/* Native QR Code Matrix */}
            <NativeQRCodeView
                value={value}
                size={size}
                color={color}
                backgroundColor={backgroundColor}
                ecl={ecl}
                logoUri={logoUri}
                logoSize={logoSize}
                logoBackgroundColor={logoBackgroundColor}
                logoBorderRadius={logoBorderRadius}
                logoMargin={logoMargin}
                style={{ width: size, height: size }}
            />

            {/* Instant Sharp Centered Logo Overlay */}
            {logo ? (
                <View
                    pointerEvents="none"
                    style={{
                        position: 'absolute',
                        top: logoOffset,
                        left: logoOffset,
                        width: logoTotalSize,
                        height: logoTotalSize,
                        backgroundColor: logoBackgroundColor,
                        borderRadius: logoBorderRadius,
                        padding: logoMargin,
                        justifyContent: 'center',
                        alignItems: 'center',
                        zIndex: 2,
                    }}
                >
                    <Image
                        source={typeof logo === 'string' ? { uri: logo } : logo}
                        style={{
                            width: logoSize,
                            height: logoSize,
                            borderRadius: Math.max(0, logoBorderRadius - logoMargin),
                        }}
                        resizeMode="cover"
                    />
                </View>
            ) : null}
        </View>
    );
});
