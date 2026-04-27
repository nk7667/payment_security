import axios, { type AxiosError, type InternalAxiosRequestConfig } from 'axios'
import { saveTokens, notifyAuthChanged } from '../auth/authStore'
import { api, AUTH_REDIRECT_HANDLED_KEY } from './api'

/** 登录/注册不应携带旧会话的 Bearer，否则少数网关或安全组件会按「已带凭证仍 401」处理，与业务 400 混淆。 */
api.interceptors.request.use((config: InternalAxiosRequestConfig) => {
  const u = config.url ?? ''
  if (u.includes('/api/auth/login') || u.includes('/api/auth/register')) {
    delete config.headers.Authorization
  }
  return config
})

function shouldSkipAuthRedirect(config: InternalAxiosRequestConfig | undefined): boolean {
  if (!config?.url) return true
  const u = config.url
  if (u.includes('/api/auth/login') || u.includes('/api/auth/register')) return true
  return false
}

api.interceptors.response.use(
  (r) => r,
  (error: AxiosError) => {
    if (!axios.isAxiosError(error)) return Promise.reject(error)
    const status = error.response?.status
    const cfg = error.config
    // 仅 401 视为「未登录/凭证失效」。本仓库后端对未带 JWT 访问受保护接口曾返回 403，若一并清 token 会在偶发 403 时误登出。
    if (
      status === 401 &&
      cfg &&
      !shouldSkipAuthRedirect(cfg) &&
      !window.location.pathname.startsWith('/login') &&
      !window.location.pathname.startsWith('/register')
    ) {
      ;(error as AxiosError & Record<string, boolean>)[AUTH_REDIRECT_HANDLED_KEY] = true
      saveTokens(null)
      notifyAuthChanged()
      window.location.replace('/login?reason=session')
    }
    return Promise.reject(error)
  },
)
