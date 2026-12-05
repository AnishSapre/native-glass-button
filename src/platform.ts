import { Platform } from 'react-native'

const androidApi = Platform.OS === 'android' ? Number(Platform.Version) : 0

/**
 * The native view exists on iOS and Android. On Android it needs the native-liquid-glass
 * package installed in the app too (it draws the glass).
 */
export const isAvailable = Platform.OS === 'ios' || Platform.OS === 'android'

/**
 * iOS 26+: the system draws the control with liquid glass (earlier iOS gets the classic
 * look). Android 13+: the full hand-built glass (Android 12 gets blur without refraction,
 * older Android a frosted look).
 */
export const hasLiquidGlass =
  (Platform.OS === 'ios' && parseInt(String(Platform.Version), 10) >= 26) || androidApi >= 33
