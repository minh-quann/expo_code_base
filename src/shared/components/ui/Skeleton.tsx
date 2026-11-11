import React, { useEffect, useRef, useState } from 'react';
import {
    View,
    StyleSheet,
    Animated,
    StyleProp,
    ViewStyle,
    DimensionValue,
    LayoutChangeEvent,
    Easing,
} from 'react-native';
import { LinearGradient } from 'expo-linear-gradient';
import { borderRadius } from '@/styles';
import { useAppTheme } from '@/styles/themeContext';
import { Colors } from '@/styles/colors';

export interface SkeletonProps {
    width?: DimensionValue;
    height?: DimensionValue;
    style?: StyleProp<ViewStyle>;
    borderRadius?: number;
    backgroundColor?: string;
}

export const Skeleton: React.FC<SkeletonProps> = ({
    width = '100%',
    height,
    style,
    borderRadius: customBorderRadius,
    backgroundColor: customBackgroundColor,
}) => {
    const theme = useAppTheme();
    const styles = getStyles(theme);
    const animatedValue = useRef(new Animated.Value(0)).current;
    const [componentWidth, setComponentWidth] = useState<number>(0);

    useEffect(() => {
        const animation = Animated.loop(
            Animated.timing(animatedValue, {
                toValue: 1,
                duration: 1600,
                easing: Easing.linear,
                useNativeDriver: true,
            })
        );
        animation.start();
        return () => animation.stop();
    }, [animatedValue]);

    const handleLayout = (event: LayoutChangeEvent): void => {
        const measuredWidth = event.nativeEvent.layout.width;
        if (measuredWidth && measuredWidth !== componentWidth) {
            setComponentWidth(measuredWidth);
        }
    };

    const sweepDistance = componentWidth > 0 ? componentWidth : 250;
    const translateX = animatedValue.interpolate({
        inputRange: [0, 1],
        outputRange: [-sweepDistance, sweepDistance],
    });

    const dynamicStyle: ViewStyle = { height };
    if (width !== undefined) dynamicStyle.width = width;
    if (customBorderRadius !== undefined) dynamicStyle.borderRadius = customBorderRadius;
    if (customBackgroundColor !== undefined) dynamicStyle.backgroundColor = customBackgroundColor;

    const shimmerColors: [string, string, string, string, string] = theme.isDark
        ? [
              'rgba(255, 255, 255, 0)',
              'rgba(255, 255, 255, 0.03)',
              'rgba(255, 255, 255, 0.10)',
              'rgba(255, 255, 255, 0.03)',
              'rgba(255, 255, 255, 0)',
          ]
        : [
              'rgba(255, 255, 255, 0)',
              'rgba(255, 255, 255, 0.35)',
              'rgba(255, 255, 255, 0.75)',
              'rgba(255, 255, 255, 0.35)',
              'rgba(255, 255, 255, 0)',
          ];

    return (
        <View style={[styles.skeletonBase, dynamicStyle, style]} onLayout={handleLayout}>
            <Animated.View style={[styles.shimmer, { transform: [{ translateX }] }]}>
                <LinearGradient
                    colors={shimmerColors}
                    locations={[0, 0.3, 0.5, 0.7, 1]}
                    start={{ x: 0, y: 0 }}
                    end={{ x: 1, y: 0 }}
                    style={StyleSheet.absoluteFill}
                />
            </Animated.View>
        </View>
    );
};

const getStyles = (theme: Colors) =>
    StyleSheet.create({
        skeletonBase: {
            backgroundColor: theme.skeleton?.base || (theme.isDark ? '#262626' : '#E5E7EB'),
            borderRadius: borderRadius.sm,
            overflow: 'hidden',
        },
        shimmer: {
            width: '100%',
            height: '100%',
            position: 'absolute',
        },
    });
