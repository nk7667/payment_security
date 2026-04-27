import { Button, Card, Form, Input, Typography, message } from 'antd'
import { useMemo } from 'react'
import { useNavigate } from 'react-router-dom'
import AuthShell from '../auth/AuthShell'
import { saveTokens, type TokenResponse } from '../auth/authStore'
import { getDeviceInfo } from '../device/deviceInfo'
import { api, getApiErrorMessage } from '../lib/api'

export default function RegisterPage() {
  const nav = useNavigate()
  const [msgApi, ctx] = message.useMessage()
  const deviceInfo = useMemo(() => getDeviceInfo(), [])

  async function onFinish(values: { username: string; password: string }) {
    try {
      const { data } = await api.post<TokenResponse>('/api/auth/register', { ...values, deviceInfo })
      saveTokens(data)
      msgApi.success('注册成功')
      nav('/shop')
    } catch (e) {
      const m = getApiErrorMessage(e)
      if (m) msgApi.error(m)
    }
  }

  return (
    <AuthShell title="注册" subtitle="创建账号并开始体验">
      {ctx}
      <Card bordered={false} styles={{ body: { padding: 0 } }} style={{ background: 'transparent' }}>
        <Form layout="vertical" onFinish={onFinish}>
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
            <Input.Password autoComplete="new-password" size="large" />
          </Form.Item>
          <Button type="primary" htmlType="submit" block size="large" className="paysec-cta">
            注册并进入商城
          </Button>
          <div style={{ marginTop: 10 }}>
            <Typography.Text type="secondary">
              已有账号？ <Typography.Link onClick={() => nav('/login')}>去登录</Typography.Link>
            </Typography.Text>
          </div>
        </Form>
      </Card>
    </AuthShell>
  )
}

