import React, {
    useState,
    useEffect,
    useRef,
    useCallback,
    useImperativeHandle,
    forwardRef,
} from 'react';
import {
    View,
    StyleSheet,
    TouchableOpacity,
    Dimensions,
    Modal,
    Pressable,
    StatusBar,
    Platform,
    ActivityIndicator,
} from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import Ionicons from 'react-native-vector-icons/Ionicons';
import { Gesture, GestureDetector, GestureHandlerRootView } from 'react-native-gesture-handler';
import Animated, {
    useSharedValue,
    useAnimatedStyle,
    withSpring,
    withTiming,
    withDelay,
    withRepeat,
    cancelAnimation,
    interpolate,
    runOnJS,
    Easing,
} from 'react-native-reanimated';
import { Text } from '@/shared/components/typography/Text';
import { borderRadius } from '@/styles';
import { useAppTheme } from '@/styles/themeContext';
import { Colors } from '@/styles/colors';
import { haptics } from '@/shared/utils/haptics';
import { playSound } from '@/shared/utils/sounds';

const CIRCLE_SIZE = 48;
const SCREEN_WIDTH = Dimensions.get('window').width;
const FULL_WIDTH = SCREEN_WIDTH - 32;

export interface WaterdropToastOptions {
    type?: 'success' | 'error' | 'info' | 'update_progress';
    text1?: string;
    text2?: string;
    duration?: number;
    visibilityTime?: number;
    position?: 'top' | 'bottom';
    autoHide?: boolean;
    topOffset?: number;
    bottomOffset?: number;
    progress?: number;
    props?: Record<string, unknown>;
}

export interface WaterdropToastRef {
    show: (options: WaterdropToastOptions) => void;
    hide: () => void;
}

class WaterdropToastController {
    private toastRef: WaterdropToastRef | null = null;

    setRef(ref: WaterdropToastRef | null): void {
        this.toastRef = ref;
    }

    show(options: WaterdropToastOptions): void {
        this.toastRef?.show(options);
    }

    hide(): void {
        this.toastRef?.hide();
    }
}

export const waterdropToast = new WaterdropToastController();

export const Toast = {
    show: (options: WaterdropToastOptions): void => {
        waterdropToast.show(options);
    },
    hide: (): void => {
        waterdropToast.hide();
    },
};

let lastFeedbackTime = 0;
const DEBOUNCE_MS = 500;

const triggerFeedback = (type: 'success' | 'error'): void => {
    const now = Date.now();
    if (now - lastFeedbackTime < DEBOUNCE_MS) return;
    lastFeedbackTime = now;

    if (type === 'success') {
        haptics.success();
        playSound('success');
    } else {
        haptics.error();
        playSound('error');
    }
};

export const WaterdropToast = forwardRef<WaterdropToastRef>((_, ref) => {
    const insets = useSafeAreaInsets();
    const theme = useAppTheme();
    const styles = getStyles(theme);

    const [visible, setVisible] = useState(false);
    const [options, setOptions] = useState<WaterdropToastOptions | null>(null);

    const dropProgress = useSharedValue(0);
    const expandProgress = useSharedValue(0);
    const dragY = useSharedValue(0);
    const progressLoop = useSharedValue(0);
    const progressPercent = useSharedValue(-1);

    const unmountTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);

    const clearUnmountTimer = (): void => {
        if (unmountTimerRef.current) {
            clearTimeout(unmountTimerRef.current);
            unmountTimerRef.current = null;
        }
    };

    const resetStateOnJS = useCallback(() => {
        setVisible(false);
        setOptions(null);
        progressPercent.value = -1;
    }, [progressPercent]);

    const hide = useCallback(() => {
        clearUnmountTimer();
        progressPercent.value = -1;

        expandProgress.value = withTiming(0, { duration: 180, easing: Easing.out(Easing.quad) });
        dropProgress.value = withDelay(
            40,
            withTiming(0, { duration: 180, easing: Easing.in(Easing.cubic) }, finished => {
                if (finished) {
                    runOnJS(resetStateOnJS)();
                }
            })
        );

        unmountTimerRef.current = setTimeout(() => {
            resetStateOnJS();
        }, 250);
    }, [dropProgress, expandProgress, progressPercent, resetStateOnJS]);

    const show = (newOptions: WaterdropToastOptions): void => {
        clearUnmountTimer();

        if (typeof newOptions.progress === 'number' && newOptions.progress >= 0) {
            progressPercent.value = withTiming(Math.min(100, Math.max(0, newOptions.progress)), {
                duration: 180,
                easing: Easing.out(Easing.quad),
            });
        } else {
            progressPercent.value = -1;
        }

        if (visible) {
            cancelAnimation(dropProgress);
            cancelAnimation(expandProgress);
            cancelAnimation(dragY);
            dragY.value = 0;

            dropProgress.value = withSpring(1, {
                damping: 15,
                stiffness: 175,
                mass: 0.65,
            });
            expandProgress.value = withSpring(1, {
                damping: 17,
                stiffness: 145,
                mass: 0.55,
                overshootClamping: true,
            });

            setOptions(newOptions);

            if (newOptions.type === 'success' || newOptions.type === 'error') {
                triggerFeedback(newOptions.type);
            }

            if (
                newOptions.type === 'update_progress' &&
                (typeof newOptions.progress !== 'number' || newOptions.progress < 0)
            ) {
                if (progressLoop.value === 0) {
                    progressLoop.value = withRepeat(
                        withTiming(1, { duration: 1200, easing: Easing.inOut(Easing.ease) }),
                        -1,
                        true
                    );
                }
            } else if (newOptions.type !== 'update_progress') {
                cancelAnimation(progressLoop);
                progressLoop.value = 0;
            }
            return;
        }

        setOptions(newOptions);
        setVisible(true);

        cancelAnimation(dropProgress);
        cancelAnimation(expandProgress);
        cancelAnimation(dragY);

        dropProgress.value = 0;
        expandProgress.value = 0;
        dragY.value = 0;

        if (newOptions.type === 'success' || newOptions.type === 'error') {
            triggerFeedback(newOptions.type);
        }

        dropProgress.value = withSpring(1, {
            damping: 15,
            stiffness: 175,
            mass: 0.65,
        });

        expandProgress.value = withDelay(
            65,
            withSpring(1, {
                damping: 17,
                stiffness: 145,
                mass: 0.55,
                overshootClamping: true,
            })
        );

        if (
            newOptions.type === 'update_progress' &&
            (typeof newOptions.progress !== 'number' || newOptions.progress < 0)
        ) {
            progressLoop.value = withRepeat(
                withTiming(1, { duration: 1200, easing: Easing.inOut(Easing.ease) }),
                -1,
                true
            );
        } else {
            progressLoop.value = 0;
        }
    };

    useEffect(() => {
        if (visible && options) {
            if (options.autoHide === false) {
                return;
            }

            const defaultDuration = options.text2 ? 4500 : 4000;
            const duration = options.duration ?? options.visibilityTime ?? defaultDuration;

            if (duration > 0) {
                const timer = setTimeout(() => {
                    hide();
                }, duration);
                return () => clearTimeout(timer);
            }
        }
    }, [visible, options, hide]);

    useImperativeHandle(ref, () => ({
        show,
        hide,
    }));

    const handleGestureDismiss = (): void => {
        clearUnmountTimer();
        unmountTimerRef.current = setTimeout(() => {
            resetStateOnJS();
        }, 160);
    };

    const panGesture = Gesture.Pan()
        .onUpdate(event => {
            'worklet';
            if (event.translationY < 0) {
                dragY.value = event.translationY;
            }
        })
        .onEnd(event => {
            'worklet';
            if (event.translationY < -15 || event.velocityY < -150) {
                dragY.value = withSpring(-120, {
                    velocity: Math.min(event.velocityY, -400),
                    damping: 16,
                    stiffness: 220,
                    mass: 0.5,
                });
                expandProgress.value = withTiming(0, { duration: 110 });
                runOnJS(handleGestureDismiss)();
            } else {
                dragY.value = withSpring(0, {
                    velocity: event.velocityY,
                    damping: 18,
                    stiffness: 220,
                });
            }
        });

    const containerAnimatedStyle = useAnimatedStyle(() => {
        const translateY = interpolate(dropProgress.value, [0, 1], [-60, 0]) + dragY.value;
        const width = interpolate(expandProgress.value, [0, 1], [CIRCLE_SIZE, FULL_WIDTH]);
        const opacity = interpolate(dropProgress.value, [0, 0.2], [0, 1]);

        return {
            opacity,
            width,
            transform: [{ translateY }],
        };
    });

    const contentAnimatedStyle = useAnimatedStyle(() => {
        const opacity = interpolate(expandProgress.value, [0, 0.25, 1], [0, 0, 1]);
        return { opacity };
    });

    const progressBarAnimatedStyle = useAnimatedStyle(() => {
        if (progressPercent.value >= 0) {
            return {
                left: '0%',
                width: `${progressPercent.value}%`,
                transform: [{ scaleX: 1 }],
            };
        }
        const left = interpolate(progressLoop.value, [0, 1], [0, 70]);
        const scaleX = interpolate(progressLoop.value, [0, 0.5, 1], [1, 1.4, 1]);
        return {
            left: `${left}%`,
            width: '35%',
            transform: [{ scaleX }],
        };
    });

    if (!visible || !options) return null;

    const toastContent = (
        <View
            pointerEvents="box-none"
            style={[styles.overlayWrapper, { top: insets.top + (options.topOffset ?? 8) }]}
        >
            <GestureDetector gesture={panGesture}>
                <Animated.View style={[styles.container, containerAnimatedStyle]}>
                    <View style={styles.iconContainer}>
                        {options.type === 'success' ? (
                            <Ionicons name="checkmark-circle" size={24} color={theme.success} />
                        ) : options.type === 'info' ? (
                            <Ionicons name="information-circle" size={24} color={theme.primary} />
                        ) : options.type === 'update_progress' ? (
                            <ActivityIndicator size="small" color={theme.primary} />
                        ) : (
                            <Ionicons name="alert-circle" size={24} color={theme.error} />
                        )}
                    </View>

                    <Animated.View style={[styles.contentRow, contentAnimatedStyle]}>
                        <View style={styles.contentContainer}>
                            {options.text1 ? (
                                <Text style={styles.text}>{options.text1}</Text>
                            ) : null}
                            {options.text2 ? (
                                <Text style={styles.subText}>{options.text2}</Text>
                            ) : null}
                            {options.type === 'update_progress' && (
                                <View style={styles.progressBarContainer}>
                                    <Animated.View
                                        style={[
                                            styles.progressBarActive,
                                            { backgroundColor: theme.primary },
                                            progressBarAnimatedStyle,
                                        ]}
                                    />
                                </View>
                            )}
                        </View>

                        <TouchableOpacity onPress={hide} style={styles.closeButton}>
                            <Ionicons name="close" size={18} color={theme.textSecondary} />
                        </TouchableOpacity>
                    </Animated.View>
                </Animated.View>
            </GestureDetector>
        </View>
    );

    if (Platform.OS === 'android') {
        return (
            <Modal
                transparent
                visible={visible}
                animationType="none"
                statusBarTranslucent
                onRequestClose={hide}
            >
                <GestureHandlerRootView style={styles.modalRoot}>
                    <StatusBar
                        barStyle={theme.isDark ? 'light-content' : 'dark-content'}
                        backgroundColor="transparent"
                        translucent
                    />
                    <Pressable style={StyleSheet.absoluteFill} onPress={hide} />
                    {toastContent}
                </GestureHandlerRootView>
            </Modal>
        );
    }

    return toastContent;
});

WaterdropToast.displayName = 'WaterdropToast';

const getStyles = (theme: Colors) =>
    StyleSheet.create({
        modalRoot: {
            flex: 1,
            backgroundColor: 'transparent',
        },
        overlayWrapper: {
            position: 'absolute',
            left: 0,
            right: 0,
            alignItems: 'center',
            zIndex: 999999,
            elevation: 999999,
        },
        container: {
            minHeight: CIRCLE_SIZE,
            backgroundColor: theme.isDark ? theme.backgroundSecondary : theme.background,
            borderRadius: borderRadius.full,
            shadowColor: theme.shadow,
            shadowOffset: { width: 0, height: 2 },
            shadowOpacity: theme.isDark ? 0.4 : 0.14,
            shadowRadius: borderRadius.full,
            elevation: 10,
            borderWidth: 1,
            borderColor: theme.isDark ? 'rgba(255, 255, 255, 0.08)' : 'rgba(0, 0, 0, 0.04)',
            flexDirection: 'row',
            alignItems: 'center',
            overflow: 'hidden',
            paddingVertical: 6,
        },
        iconContainer: {
            width: CIRCLE_SIZE,
            minHeight: CIRCLE_SIZE,
            justifyContent: 'center',
            alignItems: 'center',
            alignSelf: 'center',
        },
        contentRow: {
            width: FULL_WIDTH - CIRCLE_SIZE,
            flexDirection: 'row',
            alignItems: 'center',
            paddingRight: 16,
            paddingVertical: 2,
        },
        contentContainer: {
            flex: 1,
        },
        text: {
            fontSize: 14,
            color: theme.text,
            fontWeight: '600',
        },
        subText: {
            fontSize: 12,
            color: theme.textSecondary,
            fontWeight: '400',
            marginTop: 2,
        },
        closeButton: {
            marginLeft: 8,
            padding: 4,
            alignSelf: 'center',
        },
        progressBarContainer: {
            height: 3,
            width: '100%',
            backgroundColor: theme.isDark ? 'rgba(255, 255, 255, 0.1)' : 'rgba(0, 0, 0, 0.06)',
            borderRadius: 2,
            marginTop: 4,
            overflow: 'hidden',
        },
        progressBarActive: {
            height: '100%',
            width: '30%',
            borderRadius: 2,
        },
    });
