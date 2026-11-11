import { requireNativeModule } from 'expo-modules-core';
import {
    DocumentPickerOptions,
    DocumentPickerResponse,
    CustomDocumentPickerNativeModule,
} from './types';
import { types } from './fileTypes';
import { errorCodes, isErrorWithCode } from './errors';

export * from './types';
export * from './fileTypes';
export * from './errors';

let nativeModule: CustomDocumentPickerNativeModule | null = null;
try {
    nativeModule = requireNativeModule<CustomDocumentPickerNativeModule>('CustomDocumentPicker');
} catch (e) {
    console.warn('[CustomDocumentPicker] Failed to load native module:', e);
}

/**
 * Open system document picker to select one or multiple files.
 *
 * @param options Picker options including allowed types and multi-selection
 * @returns Array of DocumentPickerResponse objects
 */
export async function pick(options: DocumentPickerOptions = {}): Promise<DocumentPickerResponse[]> {
    if (!nativeModule) {
        throw new Error('[CustomDocumentPicker] Native module is not available');
    }

    let normalizedTypes: string[] = [];
    if (Array.isArray(options.type)) {
        normalizedTypes = options.type.flat();
    } else if (typeof options.type === 'string') {
        normalizedTypes = [options.type];
    }

    return await nativeModule.pick({
        type: normalizedTypes,
        allowMultiSelection: Boolean(options.allowMultiSelection),
        copyToCache: options.copyToCache ?? true,
        presentationStyle: options.presentationStyle,
        transitionStyle: options.transitionStyle,
    });
}

const CustomDocumentPicker = {
    pick,
    types,
    errorCodes,
    isErrorWithCode,
};

export default CustomDocumentPicker;
