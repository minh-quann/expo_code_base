import { requireNativeModule } from 'expo-modules-core';
import { CustomQRCodeView, CustomQRCodeProps, QRCodeRef, QRCodeOptions } from './CustomQRCodeView';

const CustomQRCodeNativeModule = requireNativeModule('CustomQRCodeModule');

export const CustomQRCode = {
    generateBase64: (value: string, options: QRCodeOptions = {}): Promise<string> => {
        return CustomQRCodeNativeModule.generateBase64(value, {
            size: 200,
            color: '#000000',
            backgroundColor: '#FFFFFF',
            ecl: 'H',
            logoUri: null,
            logoSize: 42,
            logoBackgroundColor: '#FFFFFF',
            logoBorderRadius: 8,
            logoMargin: 2,
            ...options,
        });
    },
    saveToFile: (value: string, fileName: string, options: QRCodeOptions = {}): Promise<string> => {
        return CustomQRCodeNativeModule.saveToFile(value, fileName, {
            size: 200,
            color: '#000000',
            backgroundColor: '#FFFFFF',
            ecl: 'H',
            logoUri: null,
            logoSize: 42,
            logoBackgroundColor: '#FFFFFF',
            logoBorderRadius: 8,
            logoMargin: 2,
            ...options,
        });
    },
};

export { CustomQRCodeView, CustomQRCodeView as default };
export type { CustomQRCodeProps, QRCodeRef, QRCodeOptions };
