import { CustomFileViewerNativeModule } from './CustomFileViewerModule';

const CustomFileViewerWeb: CustomFileViewerNativeModule = {
    async open(filePath: string): Promise<void> {
        window.open(filePath, '_blank');
    },
};

export default CustomFileViewerWeb;
