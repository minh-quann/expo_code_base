import { requireNativeModule } from 'expo-modules-core';

export interface CustomCryptoNativeModule {
    /**
     * Compute HMAC-SHA256 of a message using a Base64-encoded secret key.
     * @param message Plaintext string to sign (UTF-8)
     * @param base64Key Base64-encoded secret key
     * @returns Base64-encoded signature string
     */
    hmacSha256: (message: string, base64Key: string) => string;

    /**
     * Compute SHA256 hex digest of a message.
     * @param message Plaintext string to hash (UTF-8)
     * @returns Hex-encoded hash string
     */
    sha256: (message: string) => string;
}

let nativeModule: CustomCryptoNativeModule | null = null;
try {
    nativeModule = requireNativeModule<CustomCryptoNativeModule>('CustomCrypto');
} catch (e) {
    console.warn('[CustomCrypto] Failed to load native module:', e);
}

/**
 * Computes HMAC-SHA256 signature and returns it as a Base64 string.
 * @param message Plaintext string to sign
 * @param base64Key Base64-encoded key
 * @returns Base64-encoded HMAC-SHA256 signature
 */
export function hmacSha256(message: string, base64Key: string): string {
    if (typeof nativeModule?.hmacSha256 === 'function') {
        return nativeModule.hmacSha256(message, base64Key);
    }
    console.error('[CustomCrypto] Native module is not available');
    return '';
}

/**
 * Computes SHA-256 hash and returns it as a hex string.
 * @param message Plaintext string to hash
 * @returns Hex-encoded SHA-256 hash
 */
export function sha256(message: string): string {
    if (typeof nativeModule?.sha256 === 'function') {
        return nativeModule.sha256(message);
    }
    console.error('[CustomCrypto] Native module is not available');
    return '';
}

const CustomCrypto = {
    hmacSha256,
    sha256,
};

export default CustomCrypto;
