import React, { useEffect } from 'react';
import { StyleSheet, useWindowDimensions } from 'react-native';
import { Canvas, Fill, Shader, Skia, Blur } from '@shopify/react-native-skia';
import {
    useSharedValue,
    useDerivedValue,
    withRepeat,
    withTiming,
    Easing,
} from 'react-native-reanimated';
import { useAppTheme } from '@/styles/themeContext';

const iridescentShaderSource = `
uniform float time;
uniform vec2 resolution;
uniform float isDark;

vec4 main(vec2 FC) {
    vec2 p = (FC * 2.0 - resolution) / min(resolution.x, resolution.y);

    float t = time * 0.16;

    for(float i = 1.0; i < 4.0; i += 1.0) {
        p.x += 0.45 / i * sin(i * 2.8 * p.y + t * 0.9 + i * 1.6) + 0.15;
        p.y += 0.45 / i * cos(i * 2.8 * p.x + t * 1.1 + i * 2.4) + 0.12;
    }

    float r = sin(p.x * 2.2 + p.y * 1.4 + t * 0.6) * 0.5 + 0.5;
    float g = cos(p.x * 1.8 - p.y * 2.2 + t * 0.8) * 0.5 + 0.5;
    float b = sin((p.x + p.y) * 2.0 - t * 0.5) * 0.5 + 0.5;

    vec3 cCyan = mix(vec3(0.35, 0.94, 1.00), vec3(0.08, 0.25, 0.45), isDark);
    vec3 cMagenta = mix(vec3(1.00, 0.40, 0.85), vec3(0.40, 0.10, 0.35), isDark);
    vec3 cViolet = mix(vec3(0.70, 0.50, 1.00), vec3(0.20, 0.12, 0.40), isDark);
    vec3 cPearl = mix(vec3(1.00, 0.96, 0.98), vec3(0.05, 0.05, 0.12), isDark);

    vec3 col = mix(cCyan, cMagenta, r);
    col = mix(col, cViolet, g);
    col = mix(col, cPearl, b * 0.45);

    float wave = sin(p.x * 3.5 + p.y * 3.5 - t * 1.2) * 0.5 + 0.5;
    float gloss = pow(wave, 5.0) * (isDark > 0.5 ? 0.15 : 0.45);
    col += vec3(gloss);

    return vec4(col, 1.0);
}
`;

const iridescentShader = Skia.RuntimeEffect.Make(iridescentShaderSource);

export interface IridescentMeshBackgroundProps {
    blur?: number;
}

export const IridescentMeshBackground: React.FC<IridescentMeshBackgroundProps> = ({
    blur = 30,
}) => {
    const { width, height } = useWindowDimensions();
    const theme = useAppTheme();
    const time = useSharedValue(0);

    useEffect(() => {
        time.value = withRepeat(
            withTiming(500, { duration: 150000, easing: Easing.linear }),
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

    if (!iridescentShader) return null;

    return (
        <Canvas style={StyleSheet.absoluteFill} pointerEvents="none">
            <Fill>
                <Shader source={iridescentShader} uniforms={uniforms} />
                {blur > 0 && <Blur blur={blur} />}
            </Fill>
        </Canvas>
    );
};

export default React.memo(IridescentMeshBackground);
