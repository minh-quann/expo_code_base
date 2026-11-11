import { useState, useEffect } from 'react';
import { NetInfoState } from './types';
import { fetch, addEventListener } from './CustomNetInfoModule';

export function useNetInfo(): NetInfoState {
    const [netInfo, setNetInfo] = useState<NetInfoState>({
        type: 'unknown',
        isConnected: true,
        isInternetReachable: true,
        isWifiEnabled: false,
        details: null,
    });

    useEffect(() => {
        let isMounted = true;

        fetch().then(state => {
            if (isMounted) {
                setNetInfo(state);
            }
        });

        const unsubscribe = addEventListener(state => {
            if (isMounted) {
                setNetInfo(state);
            }
        });

        return () => {
            isMounted = false;
            unsubscribe();
        };
    }, []);

    return netInfo;
}
