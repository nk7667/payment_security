import { useSyncExternalStore } from 'react'
import { isAuthenticated, subscribeAuthChanged } from './authStore'

/** 与 localStorage + JWT exp 同步的登录态（用于顶栏是否展示「支付」等）。 */
export function useIsAuthenticated(): boolean {
  return useSyncExternalStore(
    subscribeAuthChanged,
    isAuthenticated,
    () => false,
  )
}
