export const errorCodes = Object.freeze({
    OPERATION_CANCELED: 'OPERATION_CANCELED',
    IN_PROGRESS: 'ASYNC_OP_IN_PROGRESS',
    UNABLE_TO_OPEN_FILE_TYPE: 'UNABLE_TO_OPEN_FILE_TYPE',
    NO_APP: 'ERR_NO_APP',
    FAILED_PICK: 'ERR_FAILED_PICK',
} as const);

export type ErrorCodes = (typeof errorCodes)[keyof typeof errorCodes];

export interface NativeModuleError extends Error {
    code: ErrorCodes | (string & {});
}

/**
 * Check if the error returned by document picker contains a code property.
 */
export function isErrorWithCode(error: unknown): error is NativeModuleError {
    return (
        typeof error === 'object' &&
        error !== null &&
        'code' in error &&
        typeof (error as Record<string, unknown>).code === 'string'
    );
}
