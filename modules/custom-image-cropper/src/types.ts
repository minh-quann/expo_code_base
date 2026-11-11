export interface CropData {
    offset: {
        x: number;
        y: number;
    };
    size: {
        width: number;
        height: number;
    };
    displaySize?: {
        width: number;
        height: number;
    };
    rotation?: number;
    resizeMode?: 'contain' | 'cover' | 'stretch';
    format?: 'jpeg' | 'png' | 'webp';
    quality?: number;
}

export interface CropResult {
    uri: string;
    size: {
        width: number;
        height: number;
    };
}

export interface CustomImageCropperNativeModule {
    cropImage(imageUri: string, cropData: CropData): Promise<string>;
}
