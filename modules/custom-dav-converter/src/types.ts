export interface DavConvertResult {
    success: boolean;
    outputPath: string;
    width?: number;
    height?: number;
    duration?: number;
    error?: string;
}

export interface DavConvertOptions {
    outputPath?: string;
    targetFps?: number;
    expectedDurationSec?: number;
}
