export type OrientationType =
    | 'PORTRAIT'
    | 'LANDSCAPE-LEFT'
    | 'LANDSCAPE-RIGHT'
    | 'PORTRAIT-UPSIDEDOWN'
    | 'UNKNOWN';

export type OrientationListener = (orientation: OrientationType) => void;

export interface OrientationSubscription {
    remove: () => void;
}
