import { Spin } from 'antd'
import { type ReactNode, useEffect, useState } from 'react'
import { Navigate, Route, Routes } from 'react-router-dom'
import { isAuthenticated, saveTokens } from './auth/authStore'
import { api } from './lib/api'
import AppLayout from './AppLayout'
import LoginPage from './pages/LoginPage'
import RegisterPage from './pages/RegisterPage'
import BackpackPage from './pages/BackpackPage'
import ShopPage from './pages/ShopPage'
import WalletPage from './pages/WalletPage'

/**
 * 受保护路由：本地 JWT 未过期时，再请求一次受保护接口，避免「本地仍显示登录而后端已不认」；
 * 若受保护接口返回 401，则由 axios 拦截器清空会话并跳转登录（403 不再误清 token）。
 */
function RequireAuth({ children }: { children: ReactNode }) {
  const [phase, setPhase] = useState<'checking' | 'in' | 'out'>('checking')

  useEffect(() => {
    if (!isAuthenticated()) {
      saveTokens(null)
      setPhase('out')
      return
    }
    let cancelled = false
    void api.get('/api/accounts').then(
      () => {
        if (!cancelled) setPhase('in')
      },
      () => {
        if (!cancelled) setPhase('out')
      },
    )
    return () => {
      cancelled = true
    }
  }, [])

  if (phase === 'checking') {
    return (
      <div style={{ padding: 80, textAlign: 'center' }}>
        <Spin size="large" description="校验登录态…" />
      </div>
    )
  }
  if (phase === 'out') {
    return <Navigate to="/login" replace state={{ from: '/shop' }} />
  }
  return <>{children}</>
}

export default function AppRouter() {
  return (
    <AppLayout>
      <Routes>
        <Route path="/" element={<Navigate to="/login" replace />} />
        <Route path="/register" element={<RegisterPage />} />
        <Route path="/login" element={<LoginPage />} />
        <Route path="/pay" element={<Navigate to="/shop" replace />} />
        <Route
          path="/wallet"
          element={
            <RequireAuth>
              <WalletPage />
            </RequireAuth>
          }
        />
        <Route
          path="/bag"
          element={
            <RequireAuth>
              <BackpackPage />
            </RequireAuth>
          }
        />
        <Route
          path="/shop"
          element={
            <RequireAuth>
              <ShopPage />
            </RequireAuth>
          }
        />
        <Route path="*" element={<Navigate to="/login" replace />} />
      </Routes>
    </AppLayout>
  )
}

