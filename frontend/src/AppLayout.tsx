import { Layout, Menu, Typography } from 'antd'
import { Link, useLocation } from 'react-router-dom'
import { useIsAuthenticated } from './auth/useAuth'

export default function AppLayout({ children }: { children: React.ReactNode }) {
  const loc = useLocation()
  const authed = useIsAuthenticated()

  const menuItems = [
    { key: '/register', label: <Link to="/register">注册</Link> },
    { key: '/login', label: <Link to="/login">登录</Link> },
    ...(authed
      ? [
          { key: '/wallet', label: <Link to="/wallet">我的钱包</Link> },
          { key: '/shop', label: <Link to="/shop">购买商品</Link> },
          { key: '/bag', label: <Link to="/bag">背包</Link> },
        ]
      : [
          {
            key: '/shop-locked',
            disabled: true,
            label: (
              <Typography.Text type="secondary" style={{ cursor: 'not-allowed' }}>
                购买商品（登录后可用）
              </Typography.Text>
            ),
          },
        ]),
  ]

  return (
    <Layout style={{ minHeight: '100vh' }}>
      <Layout.Header style={{ display: 'flex', alignItems: 'center' }}>
        <div style={{ color: '#fff', fontWeight: 600, marginRight: 16 }}>PaySec</div>
        <Menu
          theme="dark"
          mode="horizontal"
          selectedKeys={[
            loc.pathname === '/register'
              ? '/register'
              : loc.pathname === '/bag' && authed
                ? '/bag'
              : loc.pathname === '/wallet' && authed
                ? '/wallet'
              : loc.pathname === '/shop' && authed
                ? '/shop'
                : '/login',
          ]}
          items={menuItems}
          style={{ flex: 1 }}
        />
      </Layout.Header>
      <Layout.Content style={{ padding: 'clamp(12px, 2.2vw, 28px)' }}>{children}</Layout.Content>
    </Layout>
  )
}

