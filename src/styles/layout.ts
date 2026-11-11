/**
 * @file layout.ts
 * @description Reusable Flex layout helper objects
 */
import { ViewStyle } from 'react-native';

export const layout = {
    flex: {
        flex1: { flex: 1 } as ViewStyle,
        flexRow: { flexDirection: 'row' } as ViewStyle,
        flexColumn: { flexDirection: 'column' } as ViewStyle,
    },
    align: {
        center: { alignItems: 'center' } as ViewStyle,
        start: { alignItems: 'flex-start' } as ViewStyle,
        end: { alignItems: 'flex-end' } as ViewStyle,
        stretch: { alignItems: 'stretch' } as ViewStyle,
    },
    justify: {
        center: { justifyContent: 'center' } as ViewStyle,
        start: { justifyContent: 'flex-start' } as ViewStyle,
        end: { justifyContent: 'flex-end' } as ViewStyle,
        between: { justifyContent: 'space-between' } as ViewStyle,
        around: { justifyContent: 'space-around' } as ViewStyle,
        evenly: { justifyContent: 'space-evenly' } as ViewStyle,
    },
    centered: {
        alignItems: 'center',
        justifyContent: 'center',
    } as ViewStyle,
    row: {
        flexDirection: 'row',
        alignItems: 'center',
    } as ViewStyle,
    rowBetween: {
        flexDirection: 'row',
        alignItems: 'center',
        justifyContent: 'space-between',
    } as ViewStyle,
} as const;

export type Layout = typeof layout;
