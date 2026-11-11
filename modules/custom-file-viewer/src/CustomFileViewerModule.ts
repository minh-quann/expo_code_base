import { requireNativeModule } from 'expo-modules-core';

export interface CustomFileViewerOptions {
    displayName?: string;
    showOpenWithDialog?: boolean;
    showAppsSuggestions?: boolean;
}

export interface CustomFileViewerNativeModule {
    open(filePath: string, options?: CustomFileViewerOptions): Promise<void>;
}

export default requireNativeModule<CustomFileViewerNativeModule>('CustomFileViewer');
