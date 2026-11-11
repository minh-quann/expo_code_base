/**
 * Single BLE device discovered during scan
 */
export interface ScaleDevice {
    id: string;
    name: string;
    rssi: number;
}

/**
 * Scale telemetry payload emitted every ~150ms from ESP32 via NUS TX Characteristic
 */
export interface ScaleTelemetryData {
    deviceId?: string;
    device_Id?: string;
    scaleId?: string;
    scaleIdGuid?: string;
    gross: number;
    net: number;
    unit: 'kg' | 'g' | 't' | 'lb' | string;
    isStable: boolean;
    isOverload: boolean;
    isUnderload: boolean;
    isTareMode: boolean;
    isScaleOnline: boolean;
    rawJson?: string;
}

/**
 * Status event payload for scale connection state
 */
export interface ScaleStatusEvent {
    status: 'connecting' | 'connected' | 'disconnected';
    deviceId?: string;
    deviceName?: string;
    error?: string;
}

/**
 * Available control commands sent to ESP32 RX Characteristic:
 * ZERO = 0x01 (Về 0)
 * TARE = 0x02 (Trừ Bì)
 * CLEAR = 0x03 (Hủy Bì)
 */
export enum EScaleControlCommand {
    ZERO = 1,
    TARE = 2,
    CLEAR = 3,
}
