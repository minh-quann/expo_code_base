import CustomFileViewerModule, { CustomFileViewerOptions } from './CustomFileViewerModule';

export type { CustomFileViewerOptions };

/**
 * Open a file with the native system viewer or third-party app
 * @param filePath Local file path or file:// URI
 * @param options Viewer options
 */
export async function open(filePath: string, options?: CustomFileViewerOptions): Promise<void> {
    return CustomFileViewerModule.open(filePath, options);
}

const CustomFileViewer = {
    open,
};

export default CustomFileViewer;
