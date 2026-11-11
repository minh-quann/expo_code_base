import React, { useEffect } from 'react';
import { StyleSheet, useWindowDimensions } from 'react-native';
import { Canvas, Fill, Shader, Skia } from '@shopify/react-native-skia';
import {
    useSharedValue,
    useDerivedValue,
    withRepeat,
    withTiming,
    Easing,
} from 'react-native-reanimated';
import { useAppTheme } from '@/styles/themeContext';

const shaderSource = `
uniform float time;
uniform vec2  resolution;
uniform float isDark;

vec4 main(vec2 FC) {
    vec2 uv  = FC / resolution;
    float asp = resolution.x / resolution.y;
    float t   = time;

    vec2 b1Pos = vec2(-0.06, 0.10 - 0.025 * sin(t * 0.4));
    float b1Rad = 0.24 * (1.0 + 0.1 * sin(t * 0.15));

    vec2 b2Pos = vec2(0.80, -0.02 - 0.025 * sin(t * 0.3 + 0.5));
    float b2Rad = 0.22 * (1.0 + 0.1 * sin(t * 0.1 + 0.5));

    vec2 b3Pos = vec2(0.60, 0.40 - 0.025 * sin(t * 0.35 + 1.0));
    float b3Rad = 0.18 * (1.0 + 0.1 * sin(t * 0.12 + 1.0));

    vec2 b4Pos = vec2(0.10, 0.70 - 0.025 * sin(t * 0.28 + 2.0));
    float b4Rad = 0.30 * (1.0 + 0.1 * sin(t * 0.11 + 2.0));

    vec2 b5Pos = vec2(0.70, 0.85 - 0.025 * sin(t * 0.38 + 1.5));
    float b5Rad = 0.14 * (1.0 + 0.1 * sin(t * 0.14 + 1.5));

    vec2 d1 = uv - b1Pos; d1.x *= asp;
    vec2 d2 = uv - b2Pos; d2.x *= asp;
    vec2 d3 = uv - b3Pos; d3.x *= asp;
    vec2 d4 = uv - b4Pos; d4.x *= asp;
    vec2 d5 = uv - b5Pos; d5.x *= asp;

    float g1 = smoothstep(b1Rad, b1Rad * 0.6, length(d1));
    float g2 = smoothstep(b2Rad, b2Rad * 0.6, length(d2));
    float g3 = smoothstep(b3Rad, b3Rad * 0.6, length(d3));
    float g4 = smoothstep(b4Rad, b4Rad * 0.6, length(d4));
    float g5 = smoothstep(b5Rad, b5Rad * 0.6, length(d5));

    float bubbles = g1 + g2 + g3 + g4 + g5;

    vec3 bubbleColor = mix(
        vec3(0.00, 0.42, 1.00),
        vec3(1.00, 1.00, 1.00),
        isDark
    );

    float bubbleAlpha = mix(0.08, 0.06, isDark);
    float finalAlpha = clamp(bubbles * bubbleAlpha, 0.0, 1.0);

    return vec4(bubbleColor * finalAlpha, finalAlpha);
}
`;

const compiledShader = Skia.RuntimeEffect.Make(shaderSource);

export const FloatingBubblesShader: React.FC = () => {
    const { width, height } = useWindowDimensions();
    const theme = useAppTheme();
    const time = useSharedValue(0);

    useEffect(() => {
        time.value = withRepeat(
            withTiming(500, { duration: 100000, easing: Easing.linear }),
            -1,
            false
        );
    }, [time]);

    const uniforms = useDerivedValue(
        () => ({
            time: time.value,
            resolution: [Math.max(1, width), Math.max(1, height)],
            isDark: theme.isDark ? 1.0 : 0.0,
        }),
        [width, height, theme.isDark]
    );

    if (!compiledShader) {
        return null;
    }

    return (
        <Canvas style={StyleSheet.absoluteFill} pointerEvents="none">
            <Fill>
                <Shader source={compiledShader} uniforms={uniforms} />
            </Fill>
        </Canvas>
    );
};

export default React.memo(FloatingBubblesShader);
