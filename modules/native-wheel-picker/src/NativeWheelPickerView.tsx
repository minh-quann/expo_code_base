import { requireNativeViewManager } from 'expo-modules-core';
import * as React from 'react';
import { ViewProps, StyleProp, ViewStyle } from 'react-native';

export interface NativeWheelPickerProps extends ViewProps {
    options: string[];
    selectedIndex: number;
    textColor?: string;
    onValueChange?: (event: { nativeEvent: { selectedIndex: number } }) => void;
    style?: StyleProp<ViewStyle>;
}

const NativeView: React.ComponentType<NativeWheelPickerProps> =
    requireNativeViewManager('NativeWheelPicker');

export function NativeWheelPickerView(props: NativeWheelPickerProps) {
    return <NativeView {...props} />;
}
