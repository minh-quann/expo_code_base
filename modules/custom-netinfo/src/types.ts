export type NetInfoStateType =
    | 'none'
    | 'unknown'
    | 'cellular'
    | 'wifi'
    | 'bluetooth'
    | 'ethernet'
    | 'wimax'
    | 'vpn'
    | 'other';

export type NetInfoCellularGeneration = '2g' | '3g' | '4g' | '5g' | null;

export interface NetInfoDetails {
    isConnectionExpensive?: boolean;
    cellularGeneration?: NetInfoCellularGeneration;
    carrier?: string;
    ipAddress?: string;
    subnet?: string;
    ssid?: string;
    bssid?: string;
    strength?: number;
    frequency?: number;
    linkSpeed?: number;
    rxLinkSpeed?: number;
    txLinkSpeed?: number;
    [key: string]: unknown;
}

export interface NetInfoState {
    type: NetInfoStateType;
    isConnected: boolean | null;
    isInternetReachable: boolean | null;
    isWifiEnabled?: boolean;
    details: NetInfoDetails | null;
}

export type NetInfoChangeHandler = (state: NetInfoState) => void;

export type NetInfoSubscription = () => void;
