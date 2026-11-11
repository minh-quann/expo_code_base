import { createContext, useContext } from 'react';
import { colors, type Colors } from '@/styles/colors';

export const AppThemeContext = createContext<Colors>(colors);

/**
 * Returns the active Light or Dark theme color palette from context.
 */
export const useAppTheme = (): Colors => useContext(AppThemeContext);
