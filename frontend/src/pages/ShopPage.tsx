import {
  Alert,
  Button,
  Card,
  Col,
  Drawer,
  Divider,
  Form,
  Grid,
  List,
  Row,
  Select,
  Space,
  Statistic,
  Tag,
  Typography,
  message,
} from 'antd'
import { useCallback, useEffect, useMemo, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { loadTokens, saveTokens, type TokenResponse } from '../auth/authStore'
import { api, getApiErrorMessage } from '../lib/api'
import { base64UrlToBytes } from '../lib/base64url'
import {
  aesGcmEncrypt,
  canonicalizeTxParams,
  hmacSha256SignBase64Url,
  importRsaOaepPublicKeyFromDerBase64,
  rsaOaepEncrypt,
} from '../lib/crypto'
import {
  DEFAULT_MERCHANT_PAYEE,
  fetchShopPackages,
  getPackageById,
  type ShopPackage,
} from '../lib/shopPackages'

type AccountDto = { id: string; name: string; balanceCents: number }

type BankCardDto = { id: string; mask: string; last4: string }

type OrderCreatedDto = {
  orderId: string
  productId: string
  amountCents: number
  payee: string
  amountYuan: string
  expiresAt: string
}

type TokenizePaymentMethodResponse = { token: string; last4: string; mask: string }

const isDev = import.meta.env.DEV

/**
 * 路由层已用 RequireAuth 保护，此处不再重复 Navigate，避免与 hydrate 竞态导致误判未登录。
 */
export default function ShopPage() {
  return <ShopPageContent />
}

function ShopPageContent() {
  const nav = useNavigate()
  const [msgApi, ctx] = message.useMessage()
  const screens = Grid.useBreakpoint()
  const [packages, setPackages] = useState<ShopPackage[]>([])
  const [loadingPackages, setLoadingPackages] = useState(true)
  const [accounts, setAccounts] = useState<AccountDto[]>([])
  const [, setLoadingAccounts] = useState(true)
  const [bankCards, setBankCards] = useState<BankCardDto[]>([])
  const [loadingCards, setLoadingCards] = useState(false)
  const [buyForm] = Form.useForm()
  const [drawerOpen, setDrawerOpen] = useState(false)
  const [activeProductId, setActiveProductId] = useState<string | null>(null)

  const watchedAccountId = Form.useWatch('accountId', buyForm)
  // packageId is controlled by activeProductId; keep form field for submit payload only.

  const tokenCtx = useMemo(() => loadTokens() as TokenResponse | null, [])
  const accessToken = tokenCtx?.accessToken
  const txKid = tokenCtx?.txKid
  const txKeyBytes = useMemo(
    () => (tokenCtx?.txHmacKeyB64Url ? base64UrlToBytes(tokenCtx.txHmacKeyB64Url) : null),
    [tokenCtx],
  )

  const userId = useMemo(() => (accessToken ? parseJwtSub(accessToken) : ''), [accessToken])

  const selectedPkg = useMemo(
    () => (activeProductId ? getPackageById(packages, activeProductId) : undefined),
    [packages, activeProductId],
  )
  const needSecure = (selectedPkg?.amountCents ?? 0) >= 1

  const loadAccounts = useCallback(async () => {
    setLoadingAccounts(true)
    try {
      const { data } = await api.get<AccountDto[]>('/api/accounts')
      setAccounts(data ?? [])
    } catch (e) {
      const m = getApiErrorMessage(e)
      if (m) msgApi.error(m)
    } finally {
      setLoadingAccounts(false)
    }
  }, [msgApi])

  const loadBankCardsForAccount = useCallback(
    async (accountId: string) => {
      setLoadingCards(true)
      try {
        const { data } = await api.get<BankCardDto[]>(`/api/accounts/${accountId}/bank-cards`)
        setBankCards(data ?? [])
      } catch (e) {
        const m = getApiErrorMessage(e)
        if (m) msgApi.error(m)
        setBankCards([])
      } finally {
        setLoadingCards(false)
      }
    },
    [msgApi],
  )

  useEffect(() => {
    void loadAccounts()
  }, [loadAccounts])

  const loadPackages = useCallback(async () => {
    setLoadingPackages(true)
    try {
      const list = await fetchShopPackages()
      setPackages(list)
      if (list.length) {
        const cur = buyForm.getFieldValue('packageId') as string | undefined
        const nextId =
          cur && list.some((p) => p.id === cur) ? cur : list[0].id
        buyForm.setFieldsValue({ packageId: nextId })
      }
    } catch (e) {
      const m = getApiErrorMessage(e)
      if (m) msgApi.error(m)
    } finally {
      setLoadingPackages(false)
    }
  }, [buyForm, msgApi])

  useEffect(() => {
    void loadPackages()
  }, [loadPackages])

  useEffect(() => {
    buyForm.setFieldsValue({ bankCardId: undefined })
    if (watchedAccountId) {
      void loadBankCardsForAccount(watchedAccountId)
    } else {
      setBankCards([])
    }
  }, [watchedAccountId, buyForm, loadBankCardsForAccount])

  async function logout() {
    const t = loadTokens()
    if (t) {
      try {
        await api.post('/api/auth/logout', { refreshToken: t.refreshToken })
      } catch {
        // ignore
      }
    }
    saveTokens(null)
    msgApi.success('已退出')
    nav('/login', { replace: true })
  }

  type PurchaseFormValues = {
    accountId: string
    packageId: string
    bankCardId?: string
  }

  async function onPurchase(values: PurchaseFormValues) {
    const pkg = getPackageById(packages, values.packageId)
    if (!pkg) {
      msgApi.error('请选择套餐')
      return
    }

    const paid = pkg.amountCents >= 1

    if (paid) {
      if (!values.bankCardId) {
        msgApi.error('请选择该钱包下已绑定的银行卡')
        return
      }
      if (!txKid || !txKeyBytes || !accessToken) {
        msgApi.error('登录态不完整（缺少交易密钥），请重新登录后再付款')
        return
      }
    }

    const idempotencyKey = crypto.randomUUID().replace(/-/g, '')

    try {
      let payee = DEFAULT_MERCHANT_PAYEE
      let amountYuan = pkg.amountYuan

      let body: Record<string, unknown> = {
        accountId: values.accountId,
        payee,
        amount: amountYuan,
        idempotencyKey,
        productId: pkg.id,
      }

      if (paid && values.bankCardId && txKid && txKeyBytes) {
        const { data: ord } = await api.post<OrderCreatedDto>('/api/orders', { productId: pkg.id })
        payee = ord.payee
        amountYuan = ord.amountYuan

        const { data: pm } = await api.post<TokenizePaymentMethodResponse>(
          '/api/payment-methods/tokenize',
          { accountId: values.accountId, bankCardId: values.bankCardId },
        )

        const { data: pk } = await api.get<{ publicKey: string }>('/api/keys/rsa-public')
        const rsaPk = await importRsaOaepPublicKeyFromDerBase64(pk.publicKey)

        const orderId = ord.orderId
        const timestamp = Date.now()
        const nonce = crypto.getRandomValues(new Uint8Array(16))
        const nonceHex = Array.from(nonce)
          .map((b) => b.toString(16).padStart(2, '0'))
          .join('')

        const aad = `orderId=${orderId}&userId=${userId}&timestamp=${timestamp}`
        const aesKey = crypto.getRandomValues(new Uint8Array(32))
        const sensitiveJson = JSON.stringify({ paymentMethodToken: pm.token })
        const enc = await aesGcmEncrypt(aesKey, sensitiveJson, aad)
        const encryptedKeyB64 = await rsaOaepEncrypt(rsaPk, aesKey)

        const canonical = canonicalizeTxParams({
          amount: String(ord.amountCents),
          kid: txKid,
          nonce: nonceHex,
          orderId,
          payee: ord.payee,
          timestamp: String(timestamp),
          userId,
        })
        const signature = await hmacSha256SignBase64Url(txKeyBytes, canonical)

        body = {
          accountId: values.accountId,
          payee: ord.payee,
          amount: ord.amountYuan,
          idempotencyKey,
          productId: ord.productId,
          bankCardId: values.bankCardId,
          checkoutOrderId: ord.orderId,
          secure: {
            orderId,
            amountCents: ord.amountCents,
            payee: ord.payee,
            timestamp,
            nonce: nonceHex,
            kid: txKid,
            signature,
            encryptedFields: {
              encryptedKeyB64,
              ivB64: enc.ivB64Url,
              ciphertextB64: enc.ciphertextB64Url,
              aad,
            },
          },
        }
      }

      const { data } = await api.post<{
        purchaseId: string
        status: string
        payee: string
        amountCents: number
        transferId: string | null
      }>('/api/purchases', body)

      const modeHint = paid && isDev ? '（验签 + 加密令牌）' : ''
      msgApi.success(
        `下单成功${modeHint}：${data.status}，扣款 ${(data.amountCents / 100).toFixed(2)} 元`,
      )
      await loadAccounts()
      nav('/bag')
    } catch (e) {
      const m = getApiErrorMessage(e)
      if (m) msgApi.error(m)
    }
  }

  const canSubmit =
    !loadingPackages &&
    !!selectedPkg &&
    accounts.length > 0 &&
    (!needSecure || (watchedAccountId && bankCards.length > 0 && !loadingCards))

  function openBuyDrawer(productId: string) {
    setActiveProductId(productId)
    buyForm.setFieldsValue({ packageId: productId })
    setDrawerOpen(true)
  }

  const drawerWidth = screens.sm ? 440 : '100%'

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
            购买商品
          </Typography.Title>
          <Typography.Text type="secondary">挑选商品并完成支付</Typography.Text>
        </div>
        <div style={{ display: 'flex', gap: 8 }}>
          <Button onClick={() => nav('/wallet')}>我的钱包</Button>
          <Button onClick={() => nav('/bag')}>去背包</Button>
          <Button onClick={logout}>退出登录</Button>
        </div>
      </div>

      <Row gutter={[16, 16]}>
        <Col xs={24}>
          <Card
            styles={{ body: { padding: 16 } }}
            style={{ borderRadius: 16 }}
            title={<span style={{ letterSpacing: -0.2 }}>精选商品</span>}
            extra={
              loadingPackages ? (
                <Typography.Text type="secondary">加载中…</Typography.Text>
              ) : (
                <Typography.Text type="secondary">{packages.length} 件商品</Typography.Text>
              )
            }
          >
            {accounts.length === 0 ? (
              <Alert
                type="warning"
                showIcon
                message="请先开通钱包"
                description={
                  <span>
                    购买前需要至少一个钱包账户。请先前往「我的钱包」创建账户。
                  </span>
                }
                action={
                  <Button size="small" type="primary" onClick={() => nav('/wallet')}>
                    去开通
                  </Button>
                }
              />
            ) : null}

            <div style={{ height: 12 }} />

            <List
              grid={{ gutter: 16, xs: 1, sm: 2, md: 3, lg: 3, xl: 4, xxl: 5 }}
              loading={loadingPackages}
              dataSource={packages}
              renderItem={(p) => (
                <List.Item>
                  <Card
                    hoverable
                    className="paysec-card-hover"
                    style={{
                      borderRadius: 16,
                      border: '1px solid rgba(0,0,0,0.06)',
                      overflow: 'hidden',
                    }}
                    styles={{ body: { padding: 14 } }}
                    cover={
                      <div
                        style={{
                          height: 120,
                          display: 'flex',
                          alignItems: 'center',
                          justifyContent: 'center',
                          background:
                            'radial-gradient(1200px 400px at 20% 0%, rgba(22,119,255,0.22), transparent 60%), linear-gradient(180deg, rgba(0,0,0,0.02), rgba(0,0,0,0.00))',
                        }}
                      >
                        <div style={{ textAlign: 'center' }}>
                          <Typography.Text type="secondary" style={{ fontSize: 12 }}>
                            PaySec
                          </Typography.Text>
                          <div style={{ fontSize: 18, fontWeight: 700, letterSpacing: -0.4 }}>
                            {p.label}
                          </div>
                        </div>
                      </div>
                    }
                  >
                    <Space direction="vertical" size={10} style={{ width: '100%' }}>
                      <div style={{ display: 'flex', justifyContent: 'space-between', gap: 12 }}>
                        <div style={{ minWidth: 0 }}>
                          <Typography.Text strong style={{ display: 'block' }}>
                            {p.label}
                          </Typography.Text>
                          <Typography.Text type="secondary" style={{ fontSize: 12 }}>
                            商户：{p.payee}
                          </Typography.Text>
                        </div>
                        <div style={{ textAlign: 'right' }}>
                          <Typography.Text strong style={{ fontSize: 16, letterSpacing: -0.3 }}>
                            {p.amountYuan}
                          </Typography.Text>
                          <div>
                            <Tag color={p.amountCents >= 1 ? 'blue' : 'default'}>
                              {p.amountCents >= 1 ? '付费' : '免费'}
                            </Tag>
                          </div>
                        </div>
                      </div>

                      <Divider style={{ margin: '6px 0' }} />

                      <Button
                        type="primary"
                        block
                        className="paysec-cta"
                        disabled={accounts.length === 0}
                        onClick={() => openBuyDrawer(p.id)}
                      >
                        立即购买
                      </Button>
                    </Space>
                  </Card>
                </List.Item>
              )}
            />
          </Card>
        </Col>
      </Row>

      <Drawer
        open={drawerOpen}
        onClose={() => setDrawerOpen(false)}
        width={drawerWidth}
        title={selectedPkg ? `购买：${selectedPkg.label}` : '确认购买'}
        destroyOnClose={false}
      >
        {!selectedPkg ? (
          <Alert type="info" showIcon message="请选择商品" />
        ) : (
          <Space direction="vertical" size={12} style={{ width: '100%' }}>
            <Card
              size="small"
              styles={{ body: { padding: 12 } }}
              style={{
                borderRadius: 14,
                border: '1px solid rgba(0,0,0,0.06)',
                background: 'linear-gradient(180deg, rgba(22,119,255,0.06), rgba(22,119,255,0.02))',
              }}
            >
              <Row gutter={[12, 12]} align="middle">
                <Col flex="auto">
                  <Typography.Text type="secondary" style={{ fontSize: 12 }}>
                    商品金额
                  </Typography.Text>
                  <div style={{ display: 'flex', alignItems: 'baseline', gap: 8 }}>
                    <Typography.Title level={4} style={{ margin: 0 }}>
                      {selectedPkg.amountYuan}
                    </Typography.Title>
                    <Tag color={needSecure ? 'blue' : 'default'}>{needSecure ? '验签+加密' : '无需支付校验'}</Tag>
                  </div>
                </Col>
                <Col>
                  <Statistic title="价格（分）" value={selectedPkg.amountCents} />
                </Col>
              </Row>
            </Card>

            <Form form={buyForm} layout="vertical" onFinish={onPurchase} initialValues={{}}>
              <Form.Item
                name="accountId"
                label="付款钱包"
                rules={[{ required: true, message: '请选择账户' }]}
              >
                <Select
                  placeholder={accounts.length ? '选择钱包' : '请先创建钱包'}
                  disabled={!accounts.length}
                  options={accounts.map((a) => ({
                    value: a.id,
                    label: `${a.name}（${(a.balanceCents / 100).toFixed(2)} 元）`,
                  }))}
                />
              </Form.Item>

              {/* keep this field to reuse existing logic */}
              <Form.Item name="packageId" hidden />

              {needSecure ? (
                <Form.Item
                  name="bankCardId"
                  label="付款银行卡（与钱包绑定）"
                  rules={[{ required: true, message: '请选择银行卡' }]}
                  extra={
                    loadingCards
                      ? '加载银行卡…'
                      : bankCards.length === 0
                        ? '该钱包暂无卡，请先到「我的钱包」领取银行卡'
                        : undefined
                  }
                >
                  <Select
                    placeholder={watchedAccountId ? '选择银行卡' : '请先选择钱包'}
                    disabled={!watchedAccountId || loadingCards || bankCards.length === 0}
                    options={bankCards.map((c) => ({
                      value: c.id,
                      label: `${c.mask}（尾号 ${c.last4}）`,
                    }))}
                  />
                </Form.Item>
              ) : null}

              <Button type="primary" htmlType="submit" block disabled={!canSubmit}>
                确认下单
              </Button>
              {!canSubmit ? (
                <Typography.Text type="secondary" style={{ fontSize: 12, display: 'block', marginTop: 8 }}>
                  请先选择钱包{needSecure ? '与银行卡' : ''}。
                </Typography.Text>
              ) : null}
            </Form>
          </Space>
        )}
      </Drawer>
    </div>
  )
}

function parseJwtSub(jwt: string): string {
  const [, payload] = jwt.split('.')
  if (!payload) return ''
  const b64 = payload.replace(/-/g, '+').replace(/_/g, '/')
  const pad = b64.length % 4 === 0 ? '' : '='.repeat(4 - (b64.length % 4))
  try {
    const json = atob(b64 + pad)
    const obj = JSON.parse(json) as { sub?: string }
    return obj.sub ?? ''
  } catch {
    return ''
  }
}
