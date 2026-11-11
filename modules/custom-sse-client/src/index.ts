import CustomSseClientModule, { CustomSseEmitter } from './CustomSseClientModule';
import {
    EventType,
    EventSourceEvent,
    EventSourceListener,
    EventSourceOptions,
} from './CustomSseClient.types';
import type { EventSubscription } from 'expo-modules-core';

export * from './CustomSseClient.types';

let nextInstanceId = 1;

export class EventSource<E extends string = never> {
    readonly ERROR = -1;
    readonly CONNECTING = 0;
    readonly OPEN = 1;
    readonly CLOSED = 2;

    readonly id: string;
    readonly url: string;
    readonly method: string;
    readonly headers?: Record<string, string>;
    readonly body?: string;
    readonly timeoutBeforeConnection: number;

    status: number = this.CONNECTING;
    lastEventId: string | null = null;

    private eventHandlers: Map<string, Set<(event: unknown) => void>> = new Map();
    private subscriptions: EventSubscription[] = [];
    private openTimer: ReturnType<typeof setTimeout> | null = null;

    constructor(url: URL | string, options: EventSourceOptions = {}) {
        const hasToString =
            typeof url === 'object' &&
            url !== null &&
            typeof (url as { toString?: unknown }).toString === 'function';
        if (!url || (typeof url !== 'string' && !hasToString)) {
            throw new SyntaxError('[EventSource] Invalid URL argument.');
        }

        this.id = `sse_${Date.now()}_${nextInstanceId++}`;
        this.url = typeof url === 'string' ? url : url.toString();
        this.method = options.method?.toUpperCase() || 'GET';
        this.timeoutBeforeConnection = options.timeoutBeforeConnection ?? 0;

        if (options.headers) {
            this.headers = {};
            for (const [k, v] of Object.entries(options.headers)) {
                if (v !== undefined && v !== null) {
                    this.headers[k] = String(v);
                }
            }
        }

        if (typeof options.body === 'string') {
            this.body = options.body;
        } else if (options.body && typeof options.body === 'object') {
            this.body = JSON.stringify(options.body);
        }

        this.setupSubscriptions();

        if (this.timeoutBeforeConnection > 0) {
            this.openTimer = setTimeout(() => {
                this.open();
            }, this.timeoutBeforeConnection);
        } else {
            this.open();
        }
    }

    private setupSubscriptions(): void {
        const subOpen = CustomSseEmitter.addListener('onSseOpen', payload => {
            if (payload.id !== this.id) return;
            if (this.status !== this.CLOSED) {
                this.status = this.OPEN;
                this.dispatch('open', { type: 'open' } as EventSourceEvent<'open'>);
            }
        });

        const subEvent = CustomSseEmitter.addListener('onSseEvent', payload => {
            if (payload.id !== this.id || this.status === this.CLOSED) return;

            if (payload.lastEventId) {
                this.lastEventId = payload.lastEventId;
            }

            const eventType = (payload.event || 'message') as EventType<E>;
            const eventObj = {
                type: eventType,
                data: payload.data ?? null,
                lastEventId: this.lastEventId,
                url: this.url,
            } as EventSourceEvent<typeof eventType>;

            this.dispatch(eventType, eventObj);
        });

        const subError = CustomSseEmitter.addListener('onSseError', payload => {
            if (payload.id !== this.id || this.status === this.CLOSED) return;
            this.status = this.ERROR;
            const errorObj: EventSourceEvent<'error'> = {
                type: 'error',
                message: payload.message || 'Stream error',
                xhrState: payload.xhrState ?? 4,
                xhrStatus: payload.xhrStatus ?? 0,
            };
            this.dispatch('error', errorObj);
        });

        const subClose = CustomSseEmitter.addListener('onSseClose', payload => {
            if (payload.id !== this.id) return;
            if (this.status !== this.CLOSED) {
                this.status = this.CLOSED;
                this.dispatch('close', { type: 'close' } as EventSourceEvent<'close'>);
            }
            this.cleanupSubscriptions();
        });

        this.subscriptions.push(subOpen, subEvent, subError, subClose);
    }

    private cleanupSubscriptions(): void {
        for (const sub of this.subscriptions) {
            sub.remove();
        }
        this.subscriptions = [];
    }

    open(): void {
        if (this.status === this.CLOSED) return;
        this.status = this.CONNECTING;
        CustomSseClientModule.connect(this.id, this.url, {
            method: this.method,
            headers: this.headers,
            body: this.body,
        });
    }

    close(): void {
        if (this.openTimer) {
            clearTimeout(this.openTimer);
            this.openTimer = null;
        }

        if (this.status !== this.CLOSED) {
            this.status = this.CLOSED;
            this.dispatch('close', { type: 'close' } as EventSourceEvent<'close'>);
        }

        CustomSseClientModule.close(this.id);
        this.cleanupSubscriptions();
    }

    addEventListener<T extends EventType<E>>(type: T, listener: EventSourceListener<E, T>): void {
        let listeners = this.eventHandlers.get(type);
        if (!listeners) {
            listeners = new Set();
            this.eventHandlers.set(type, listeners);
        }
        listeners.add(listener as unknown as (event: unknown) => void);
    }

    removeEventListener<T extends EventType<E>>(
        type: T,
        listener: EventSourceListener<E, T>
    ): void {
        const listeners = this.eventHandlers.get(type);
        if (listeners) {
            listeners.delete(listener as unknown as (event: unknown) => void);
            if (listeners.size === 0) {
                this.eventHandlers.delete(type);
            }
        }
    }

    removeAllEventListeners<T extends EventType<E>>(type?: T): void {
        if (type !== undefined) {
            this.eventHandlers.delete(type);
        } else {
            this.eventHandlers.clear();
        }
    }

    dispatch<T extends EventType<E>>(type: T, data: EventSourceEvent<T>): void {
        const listeners = this.eventHandlers.get(type);
        if (!listeners || listeners.size === 0) return;
        for (const listener of Array.from(listeners)) {
            try {
                listener(data);
            } catch (err) {
                console.error(`[EventSource] Error in '${String(type)}' listener:`, err);
            }
        }
    }

    /**
     * Compatibility hook for legacy code checking/patching _pollAgain
     */
    _pollAgain(_time?: number, _allowZero?: boolean): void {
        // No-op in native streaming architecture
    }
}

export default EventSource;
