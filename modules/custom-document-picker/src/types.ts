export interface DocumentPickerResponse {
    /**
     * URI of the picked file. Percent-encoded file:// (iOS/Android cached) or content:// URI.
     */
    uri: string;
    /**
     * Local cached file URI if available.
     */
    fileCopyUri?: string | null;
    /**
     * Display name of the file including extension.
     */
    name: string | null;
    /**
     * File size in bytes.
     */
    size: number | null;
    /**
     * MIME type of the file (e.g. application/pdf).
     */
    type: string | null;
    /**
     * Native type identifier (MIME type on Android, UTType identifier on iOS).
     */
    nativeType?: string | null;
    /**
     * Whether the picked file matched the requested type. Always true on iOS.
     */
    hasRequestedType?: boolean;
    /**
     * Optional error details if reading metadata failed.
     */
    error?: string | null;
}

export interface DocumentPickerOptions {
    /**
     * Allowed MIME types (Android) or UTTypes (iOS). Can use predefined values from `types`.
     */
    type?: string | string[];
    /**
     * Whether to allow multiple file selection. Defaults to false.
     */
    allowMultiSelection?: boolean;
    /**
     * Whether to copy the picked file to app's cache directory. Defaults to true.
     */
    copyToCache?: boolean;
    /**
     * Modal presentation style (iOS only).
     */
    presentationStyle?: 'fullScreen' | 'pageSheet' | 'formSheet' | 'overFullScreen';
    /**
     * Modal transition style (iOS only).
     */
    transitionStyle?: 'coverVertical' | 'flipHorizontal' | 'crossDissolve' | 'partialCurl';
}

export interface CustomDocumentPickerNativeModule {
    pick(options?: {
        type?: string[];
        allowMultiSelection?: boolean;
        copyToCache?: boolean;
        presentationStyle?: string;
        transitionStyle?: string;
    }): Promise<DocumentPickerResponse[]>;
}
