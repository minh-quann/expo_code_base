import { ViewStyle, StyleProp } from 'react-native';

export type VideoResizeMode = 'cover' | 'contain';

export interface VideoDimensionsPayload {
    width: number;
    height: number;
}

export interface ErrorPayload {
    message: string;
}

export interface CustomCameraStreamProps {
    /** WHEP stream URL or base camera stream URL */
    url: string;
    /** Whether audio is muted (default: true) */
    isMuted?: boolean;
    /** Scale mode: 'cover' (aspect fill) or 'contain' (aspect fit) */
    resizeMode?: VideoResizeMode;
    /** Paused state to halt decoding when offscreen */
    paused?: boolean;
    /** Style for container view */
    style?: StyleProp<ViewStyle>;
    /** Triggered when WebRTC peer connection successfully connects */
    onConnected?: () => void;
    /** Triggered when WebRTC connection disconnects or fails */
    onDisconnected?: () => void;
    /** Triggered when an error occurs during signaling or streaming */
    onError?: (error: ErrorPayload) => void;
    /** Triggered when the very first video frame is decoded and displayed */
    onFirstFrameRendered?: () => void;
    /** Triggered when video resolution changes or becomes available */
    onVideoDimensionsChanged?: (dimensions: VideoDimensionsPayload) => void;
}
