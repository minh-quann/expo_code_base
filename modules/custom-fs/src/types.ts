export type FileEncoding = 'utf8' | 'ascii' | 'base64';

export interface RawStatResult {
    path: string;
    size: number;
    mtime: number;
    ctime: number;
    isFile: boolean;
    isDirectory: boolean;
}

export interface StatResult {
    path: string;
    size: number;
    mtime: number;
    ctime: number;
    isFile: () => boolean;
    isDirectory: () => boolean;
}

export interface ReadDirItem {
    name: string;
    path: string;
    size: number;
    mtime: number;
    isFile: boolean;
    isDirectory: boolean;
}

export interface DownloadProgressEvent {
    jobId: number;
    bytesWritten: number;
    contentLength: number;
}

export interface DownloadProgressCallbackResult {
    jobId: number;
    bytesWritten: number;
    contentLength: number;
}

export interface DownloadFileOptions {
    fromUrl: string;
    toFile: string;
    headers?: Record<string, string>;
    progressDivider?: number;
    progressInterval?: number;
    readTimeout?: number;
    connectionTimeout?: number;
    progress?: (res: DownloadProgressCallbackResult) => void;
    begin?: (res: {
        jobId: number;
        statusCode: number;
        contentLength: number;
        headers: Record<string, string>;
    }) => void;
    [key: string]: unknown;
}

export interface DownloadResult {
    jobId: number;
    statusCode: number;
    bytesWritten: number;
}

export type CustomFSEvents = {
    onDownloadProgress: (event: DownloadProgressEvent) => void;
};

export interface CustomFSNativeModule {
    DocumentDirectoryPath: string;
    CachesDirectoryPath: string;
    DownloadDirectoryPath: string;
    TemporaryDirectoryPath: string;

    exists: (path: string) => Promise<boolean>;
    stat: (path: string) => Promise<RawStatResult>;
    readFile: (path: string, encoding: string) => Promise<string>;
    writeFile: (path: string, content: string, encoding: string) => Promise<void>;
    copyFile: (fromPath: string, toPath: string) => Promise<void>;
    moveFile: (fromPath: string, toPath: string) => Promise<void>;
    unlink: (path: string) => Promise<void>;
    mkdir: (path: string) => Promise<void>;
    readDir: (path: string) => Promise<ReadDirItem[]>;
    scanFile: (path: string) => Promise<string>;
    downloadFile: (options: {
        jobId: number;
        fromUrl: string;
        toFile: string;
        headers?: Record<string, string>;
    }) => Promise<DownloadResult>;
    stopDownload: (jobId: number) => void;
}
