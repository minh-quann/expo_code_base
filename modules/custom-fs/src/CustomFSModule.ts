import { NativeModule, requireNativeModule, EventEmitter } from 'expo-modules-core';
import {
    CustomFSEvents,
    CustomFSNativeModule,
    DownloadFileOptions,
    DownloadResult,
    FileEncoding,
    ReadDirItem,
    StatResult,
} from './types';

declare class CustomFSNativeModuleClass
    extends NativeModule<CustomFSEvents>
    implements CustomFSNativeModule
{
    DocumentDirectoryPath: string;
    CachesDirectoryPath: string;
    DownloadDirectoryPath: string;
    TemporaryDirectoryPath: string;

    exists(path: string): Promise<boolean>;
    stat(path: string): Promise<{
        path: string;
        size: number;
        mtime: number;
        ctime: number;
        isFile: boolean;
        isDirectory: boolean;
    }>;
    readFile(path: string, encoding: string): Promise<string>;
    writeFile(path: string, content: string, encoding: string): Promise<void>;
    copyFile(fromPath: string, toPath: string): Promise<void>;
    moveFile(fromPath: string, toPath: string): Promise<void>;
    unlink(path: string): Promise<void>;
    mkdir(path: string): Promise<void>;
    readDir(path: string): Promise<ReadDirItem[]>;
    scanFile(path: string): Promise<string>;
    downloadFile(options: {
        jobId: number;
        fromUrl: string;
        toFile: string;
        headers?: Record<string, string>;
    }): Promise<DownloadResult>;
    stopDownload(jobId: number): void;
}

let nativeModule: CustomFSNativeModuleClass | null = null;
try {
    nativeModule = requireNativeModule<CustomFSNativeModuleClass>('CustomFS');
} catch (e) {
    console.warn('[CustomFS] Failed to load native module:', e);
}

const CustomFSEmitter = nativeModule ? new EventEmitter<CustomFSEvents>(nativeModule) : null;

let nextJobId = 1;

/**
 * Normalizes file path for cross-platform usage.
 */
function normalizePath(filePath: string): string {
    if (!filePath) return '';
    let clean = filePath.trim();
    if (clean.startsWith('file://')) {
        clean = clean.substring(7);
    }
    return clean;
}

// Directory Constants
export const DocumentDirectoryPath: string = nativeModule?.DocumentDirectoryPath ?? '';
export const CachesDirectoryPath: string = nativeModule?.CachesDirectoryPath ?? '';
export const DownloadDirectoryPath: string =
    nativeModule?.DownloadDirectoryPath || DocumentDirectoryPath;
export const TemporaryDirectoryPath: string =
    nativeModule?.TemporaryDirectoryPath || CachesDirectoryPath;

/**
 * Check if a file or directory exists.
 */
export async function exists(path: string): Promise<boolean> {
    if (!nativeModule) return false;
    return nativeModule.exists(normalizePath(path));
}

/**
 * Get metadata/stats of a file or directory.
 */
export async function stat(path: string): Promise<StatResult> {
    if (!nativeModule) {
        throw new Error('[CustomFS] Native module is not available');
    }
    const raw = await nativeModule.stat(normalizePath(path));
    return {
        path: raw.path,
        size: Number(raw.size),
        mtime: Number(raw.mtime),
        ctime: Number(raw.ctime),
        isFile: () => raw.isFile,
        isDirectory: () => raw.isDirectory,
    };
}

/**
 * Read content of a file as utf8 or base64.
 */
export async function readFile(path: string, encoding: FileEncoding = 'utf8'): Promise<string> {
    if (!nativeModule) {
        throw new Error('[CustomFS] Native module is not available');
    }
    return nativeModule.readFile(normalizePath(path), encoding);
}

/**
 * Write string or base64 data to a file.
 */
export async function writeFile(
    path: string,
    content: string,
    encoding: FileEncoding = 'utf8'
): Promise<void> {
    if (!nativeModule) {
        throw new Error('[CustomFS] Native module is not available');
    }
    return nativeModule.writeFile(normalizePath(path), content, encoding);
}

/**
 * Copy file from source to destination.
 */
export async function copyFile(fromPath: string, toPath: string): Promise<void> {
    if (!nativeModule) {
        throw new Error('[CustomFS] Native module is not available');
    }
    return nativeModule.copyFile(normalizePath(fromPath), normalizePath(toPath));
}

/**
 * Move file from source to destination.
 */
export async function moveFile(fromPath: string, toPath: string): Promise<void> {
    if (!nativeModule) {
        throw new Error('[CustomFS] Native module is not available');
    }
    return nativeModule.moveFile(normalizePath(fromPath), normalizePath(toPath));
}

/**
 * Delete a file or directory.
 */
export async function unlink(path: string): Promise<void> {
    if (!nativeModule) {
        throw new Error('[CustomFS] Native module is not available');
    }
    return nativeModule.unlink(normalizePath(path));
}

/**
 * Create a directory recursively.
 */
export async function mkdir(path: string): Promise<void> {
    if (!nativeModule) {
        throw new Error('[CustomFS] Native module is not available');
    }
    return nativeModule.mkdir(normalizePath(path));
}

/**
 * List files and directories in a path.
 */
export async function readDir(path: string): Promise<ReadDirItem[]> {
    if (!nativeModule) {
        throw new Error('[CustomFS] Native module is not available');
    }
    return nativeModule.readDir(normalizePath(path));
}

/**
 * Trigger media scanner on Android for immediate visibility in gallery/file picker.
 */
export async function scanFile(path: string): Promise<string> {
    if (!nativeModule) return path;
    return nativeModule.scanFile(normalizePath(path));
}

/**
 * Download a file from a URL to destination path with progress callback.
 * Returns an object with jobId and a promise, matching RNFS downloadFile API.
 */
export function downloadFile(options: DownloadFileOptions): {
    jobId: number;
    promise: Promise<DownloadResult>;
} {
    if (!nativeModule) {
        return {
            jobId: -1,
            promise: Promise.reject(new Error('[CustomFS] Native module is not available')),
        };
    }

    const jobId = nextJobId++;
    const { fromUrl, toFile, headers, progress } = options;

    let progressSubscription: { remove: () => void } | null = null;
    if (progress && CustomFSEmitter) {
        progressSubscription = CustomFSEmitter.addListener(
            'onDownloadProgress',
            (event: { jobId: number; bytesWritten: number; contentLength: number }) => {
                if (event.jobId === jobId) {
                    progress({
                        jobId,
                        bytesWritten: Number(event.bytesWritten),
                        contentLength: Number(event.contentLength),
                    });
                }
            }
        );
    }

    const promise = nativeModule
        .downloadFile({
            jobId,
            fromUrl,
            toFile: normalizePath(toFile),
            headers,
        })
        .finally(() => {
            progressSubscription?.remove();
        });

    return {
        jobId,
        promise,
    };
}

/**
 * Stop/cancel an active download job.
 */
export function stopDownload(jobId: number): void {
    if (!nativeModule) return;
    nativeModule.stopDownload(jobId);
}

const CustomFS = {
    DocumentDirectoryPath,
    CachesDirectoryPath,
    DownloadDirectoryPath,
    TemporaryDirectoryPath,
    exists,
    stat,
    readFile,
    writeFile,
    copyFile,
    moveFile,
    unlink,
    mkdir,
    readDir,
    scanFile,
    downloadFile,
    stopDownload,
};

export default CustomFS;
