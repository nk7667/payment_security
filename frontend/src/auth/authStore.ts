import { setAccessToken } from '../lib/api'

export type TokenResponse = {
  accessToken: string
  refreshToken: string
  accessExpiresInSeconds: number
  refreshExpiresInSeconds: number
  txKid: string
  txHmacKeyB64Url: string
}

const LS_KEY = 'paysec.tokens'

/** 解析 JWT payload（仅用于前端 exp 校验，不做签名校验）。 */
function parseJwtPayload(jwt: string): { exp?: number } | null {
  try {
    const parts = jwt.split('.')
    if (parts.length < 2) return null
    const payload = parts[1]
    const b64 = payload.replace(/-/g, '+').replace(/_/g, '/')
    const pad = b64.length % 4 === 0 ? '' : '='.repeat(4 - (b64.length % 4))
    return JSON.parse(atob(b64 + pad)) as { exp?: number }
  } catch {
    return null
  }
}

/**
 * 是否视为“已登录可访问受保护页”：必须有 accessToken，且未过期（按 JWT exp，留 10s 时钟偏差）。
 */
export function isAuthenticated(): boolean {
  const t = loadTokens()
  if (!t?.accessToken) return false
  const p = parseJwtPayload(t.accessToken)
  const exp = p?.exp
  if (typeof exp !== 'number') return false
  return Date.now() < exp * 1000 - 10_000
}

export function loadTokens(): TokenResponse | null {
  const raw = localStorage.getItem(LS_KEY)
  if (!raw) return null
  try {
    const t = JSON.parse(raw) as TokenResponse
    if (!t?.accessToken) return null
    return t
  } catch {
    return null
  }
}

const AUTH_CHANGED = 'paysec-auth-changed'

/** 登录态变更后通知 UI（顶栏菜单、路由等）。 */
export function notifyAuthChanged() {
  window.dispatchEvent(new Event(AUTH_CHANGED))
}

export function subscribeAuthChanged(cb: () => void) {
  window.addEventListener(AUTH_CHANGED, cb)
  return () => window.removeEventListener(AUTH_CHANGED, cb)
}

export function saveTokens(t: TokenResponse | null) {
  if (!t) {
    localStorage.removeItem(LS_KEY)
    setAccessToken(null)
  } else {
    localStorage.setItem(LS_KEY, JSON.stringify(t))
    setAccessToken(t.accessToken)
  }
  notifyAuthChanged()
}

/**
 * 刷新整页 / 新开标签时：localStorage 里已有 token，但 axios 默认未带 Authorization，受保护接口会 403。
 * 在应用入口调用一次，与 {@link isAuthenticated} 一致（仅未过期 token 会写入）。
 */
export function hydrateAuth() {
  if (!isAuthenticated()) return
  const t = loadTokens()
  if (t?.accessToken) setAccessToken(t.accessToken)
}

