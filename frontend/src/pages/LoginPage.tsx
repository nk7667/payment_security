import { Button, Card, Form, Input, Typography, message } from 'antd'
import { useEffect, useMemo } from 'react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import AuthShell from '../auth/AuthShell'
import { saveTokens, type TokenResponse } from '../auth/authStore'
import { getDeviceInfo } from '../device/deviceInfo'
import { api, getApiErrorMessage } from '../lib/api'

export default function LoginPage() {
  const nav = useNavigate()
  const [searchParams, setSearchParams] = useSearchParams()
  const [msgApi, ctx] = message.useMessage()
  const deviceInfo = useMemo(() => getDeviceInfo(), [])
  const [form] = Form.useForm<{ username: string; password: string }>()

  useEffect(() => {
    if (searchParams.get('reason') === 'session') {
      msgApi.warning('登录已失效或未授权，请重新登录')
      const next = new URLSearchParams(searchParams)
      next.delete('reason')
      setSearchParams(next, { replace: true })
    }
  }, [msgApi, searchParams, setSearchParams])

  async function onFinish(values: { username: string; password: string }) {
    try {
      const { data } = await api.post<TokenResponse>('/api/auth/login', { ...values, deviceInfo })
      saveTokens(data)
      msgApi.success('登录成功')
      nav('/shop')
    } catch (e) {
      const msg = getApiErrorMessage(e)
      if (msg) msgApi.error(msg)
      if (msg === '用户名或密码错误') {
        form.setFields([
          { name: 'username', errors: ['用户名或密码错误'] },
          { name: 'password', errors: ['用户名或密码错误'] },
        ])
      }
    }
  }

  return (
    <AuthShell title="登录" subtitle="使用你的账号进入系统">
      {ctx}
      <Card bordered={false} styles={{ body: { padding: 0 } }} style={{ background: 'transparent' }}>
        <Form form={form} layout="vertical" onFinish={onFinish}>
          <Form.Item
            name="username"
            label="用户名"
            rules={[
              { required: true, message: '请输入用户名' },
              { pattern: /^[a-zA-Z0-9_]{3,64}$/, message: '用户名仅允许字母/数字/下划线，长度3-64' },
            ]}
          >
            <Input autoComplete="username" size="large" />
          </Form.Item>
          <Form.Item name="password" label="密码" rules={[{ required: true, min: 8, message: '密码至少8位' }]}>
            <Input.Password autoComplete="current-password" size="large" />
          </Form.Item>
          <Button type="primary" htmlType="submit" block size="large" className="paysec-cta">
            登录并进入商城
          </Button>
          <div style={{ marginTop: 10 }}>
            <Typography.Text type="secondary">
              还没有账号？{' '}
              <Typography.Link onClick={() => nav('/register')}>去注册</Typography.Link>
            </Typography.Text>
          </div>
        </Form>
      </Card>
    </AuthShell>
  )
}

