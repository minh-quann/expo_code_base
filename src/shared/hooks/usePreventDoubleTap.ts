import { useCallback, useRef, useState } from 'react';
import { Keyboard } from 'react-native';

/**
 * Prevents duplicate rapid button invocations for both synchronous and async handlers.
 * Returns [wrappedHandler, isProcessing].
 */
export const usePreventDoubleTap = (
    callback?: (...args: unknown[]) => void | Promise<void>,
    delay: number = 500
): [(...args: unknown[]) => void, boolean] => {
    const isBlocked = useRef(false);
    const [isProcessing, setIsProcessing] = useState(false);

    const handler = useCallback(
        (...args: unknown[]) => {
            if (!callback || isBlocked.current) return;

            Keyboard.dismiss();
            isBlocked.current = true;

            const result = callback(...args);

            if (result && typeof (result as Promise<void>).then === 'function') {
                setIsProcessing(true);
                const unblock = () => {
                    isBlocked.current = false;
                    setIsProcessing(false);
                };
                (result as Promise<void>).then(unblock, unblock);
            } else {
                setTimeout(() => {
                    isBlocked.current = false;
                }, delay);
            }
        },
        [callback, delay]
    );

    return [handler, isProcessing];
};
