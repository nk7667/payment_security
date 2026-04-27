import { Alert, Button, Card, Col, Divider, Form, Input, List, Row, Skeleton, Space, Statistic, Typography, message } from 'antd'
import { useCallback, useEffect, useMemo, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { api, getApiErrorMessage } from '../lib/api'

type AccountDto = { id: string; name: string; balanceCents: number }
type BankCardDto = { id: string; mask: string; last4: string }
type AccountCreatedDto = { id: string; name: string; balanceCents: number; bankCards: BankCardDto[] }

export default function WalletPage() {
  const nav = useNavigate()
  const [msgApi, ctx] = message.useMessage()
  const [accounts, setAccounts] = useState<AccountDto[]>([])
  const [loading, setLoading] = useState(true)
  const [creating, setCreating] = useState(false)
  const [createForm] = Form.useForm()

  const totalBalanceYuan = useMemo(
    () => accounts.reduce((sum, a) => sum + (a.balanceCents ?? 0), 0) / 100,
    [accounts],
  )
  const maxBalanceYuan = useMemo(
    () => (accounts.length ? Math.max(...accounts.map((a) => a.balanceCents ?? 0)) / 100 : 0),
    [accounts],
  )

  const loadAccounts = useCallback(async () => {
    setLoading(true)
    try {
      const { data } = await api.get<AccountDto[]>('/api/accounts')
      setAccounts(data ?? [])
    } catch (e) {
      const m = getApiErrorMessage(e)
      if (m) msgApi.error(m)
      setAccounts([])
    } finally {
      setLoading(false)
    }
  }, [msgApi])

  useEffect(() => {
    void loadAccounts()
  }, [loadAccounts])

  async function onCreateWallet(values: { name: string; initialAmount: string }) {
    setCreating(true)
    try {
      const { data } = await api.post<AccountCreatedDto>('/api/accounts', {
        name: values.name,
        initialAmount: values.initialAmount.trim(),
      })
      const masks = data.bankCards?.map((c) => c.mask).join('、') ?? ''
      msgApi.success(masks ? `账户已创建，已绑定银行卡：${masks}` : '账户已创建')
      createForm.resetFields()
      await loadAccounts()
    } catch (e) {
      const m = getApiErrorMessage(e)
      if (m) msgApi.error(m)
    } finally {
      setCreating(false)
    }
  }

  async function onIssueCard(accountId: string) {
    try {
      const { data } = await api.post<BankCardDto>(`/api/accounts/${accountId}/bank-cards`)
      msgApi.success(`已领取新卡：${data.mask}`)
      await loadAccounts()
    } catch (e) {
      const m = getApiErrorMessage(e)
      if (m) msgApi.error(m)
    }
  }

  return (
    <div
      className="paysec-page"
      style={{
        width: '100%',
        maxWidth: 'clamp(360px, 96vw, 1800px)',
        margin: 'clamp(14px, 3vw, 32px) auto',
        padding: '0 clamp(12px, 2.2vw, 24px) 56px',
      }}
    >
      {ctx}
      <div
        style={{
          display: 'flex',
          alignItems: 'flex-end',
          justifyContent: 'space-between',
          gap: 16,
          marginBottom: 16,
        }}
      >
        <div>
          <Typography.Title level={2} style={{ margin: 0, letterSpacing: -0.3 }}>
            我的钱包
          </Typography.Title>
          <Typography.Text type="secondary">概览与明细</Typography.Text>
        </div>
        <div style={{ display: 'flex', gap: 8 }}>
          <Button type="primary" onClick={() => nav('/shop')}>
            去购买商品
          </Button>
        </div>
      </div>

      <Row gutter={[12, 12]} style={{ marginBottom: 16 }}>
        <Col xs={24} sm={8}>
          <Card className="paysec-card-hover" styles={{ body: { padding: 14 } }} style={{ borderRadius: 14 }}>
            <Statistic title="账户数量" value={loading ? '-' : accounts.length} />
          </Card>
        </Col>
        <Col xs={24} sm={8}>
          <Card className="paysec-card-hover" styles={{ body: { padding: 14 } }} style={{ borderRadius: 14 }}>
            <Statistic title="总余额（元）" value={loading ? '-' : totalBalanceYuan.toFixed(2)} />
          </Card>
        </Col>
        <Col xs={24} sm={8}>
          <Card className="paysec-card-hover" styles={{ body: { padding: 14 } }} style={{ borderRadius: 14 }}>
            <Statistic title="单账户最高余额（元）" value={loading ? '-' : maxBalanceYuan.toFixed(2)} />
          </Card>
        </Col>
      </Row>

      <Row gutter={[16, 16]}>
        <Col xs={24} lg={14}>
          <Card title="账户" styles={{ body: { padding: 16 } }}>
            {loading ? (
              <Skeleton active paragraph={{ rows: 6 }} />
            ) : accounts.length === 0 ? (
              <Alert type="info" showIcon message="暂无钱包账户" description="请在右侧创建钱包后再进行购买。" />
            ) : (
              <Space direction="vertical" size={10} style={{ width: '100%' }}>
                <Typography.Text type="secondary" style={{ fontSize: 12 }}>
                  已创建的钱包账户
                </Typography.Text>
                <List
                  grid={{ gutter: 12, xs: 1, sm: 2, md: 2, lg: 2, xl: 2, xxl: 3 }}
                  dataSource={accounts}
                  renderItem={(a) => (
                    <List.Item>
                      <Card
                        className="paysec-card-hover"
                        styles={{ body: { padding: 14 } }}
                        style={{ borderRadius: 14, border: '1px solid rgba(0,0,0,0.06)' }}
                        title={
                          <div style={{ display: 'flex', alignItems: 'baseline', justifyContent: 'space-between', gap: 12 }}>
                            <Typography.Text strong style={{ fontSize: 14 }}>
                              {a.name}
                            </Typography.Text>
                            <Typography.Text strong style={{ fontSize: 14, letterSpacing: -0.2 }}>
                              {(a.balanceCents / 100).toFixed(2)} 元
                            </Typography.Text>
                          </div>
                        }
                      >
                        <Space direction="vertical" size={10} style={{ width: '100%' }}>
                          <div>
                            <Typography.Text type="secondary" style={{ fontSize: 12 }}>
                              账户 ID
                            </Typography.Text>
                            <div style={{ display: 'flex', justifyContent: 'space-between', gap: 10 }}>
                              <Typography.Text
                                style={{ fontSize: 12, wordBreak: 'break-all' }}
                                copyable={{ text: a.id }}
                              >
                                {a.id}
                              </Typography.Text>
                            </div>
                          </div>
                          <Button type="primary" block onClick={() => onIssueCard(a.id)} className="paysec-cta">
                            再领一张卡
                          </Button>
                        </Space>
                      </Card>
                    </List.Item>
                  )}
                />
              </Space>
            )}
          </Card>
        </Col>

        <Col xs={24} lg={10}>
          <div style={{ position: 'sticky', top: 16 }}>
            <Card title="开通钱包" styles={{ body: { padding: 16 } }}>
            <Typography.Text type="secondary" style={{ fontSize: 12 }}>
              创建新钱包账户并充值，用于后续购买。
            </Typography.Text>
            <Divider style={{ margin: '12px 0' }} />
            <Form
              form={createForm}
              layout="vertical"
              onFinish={onCreateWallet}
              initialValues={{ name: '我的钱包', initialAmount: '100.00' }}
            >
              <Form.Item name="name" label="账户名称" rules={[{ required: true, message: '请输入名称' }]}>
                <Input placeholder="例如：我的钱包" />
              </Form.Item>
              <Form.Item
                name="initialAmount"
                label="初始金额（元）"
                rules={[{ required: true, message: '请输入金额' }]}
              >
                <Input placeholder="100.00" />
              </Form.Item>
              <Button type="primary" htmlType="submit" loading={creating} block className="paysec-cta">
                创建账户
              </Button>
            </Form>
            </Card>
          </div>
        </Col>
      </Row>
    </div>
  )
}

