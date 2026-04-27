import { Badge, Card, Col, Row, Skeleton, Space, Tag, Typography, message } from 'antd'
import { useEffect, useMemo, useState } from 'react'
import { api, getApiErrorMessage } from '../lib/api'

type InventoryItem = {
  purchaseId: string
  productId: string | null
  productLabel: string
  payee: string
  amountCents: number
  amountYuan: string
  status: string
  purchasedAt: string
}

function svgDataUrl(svg: string) {
  return `data:image/svg+xml;charset=utf-8,${encodeURIComponent(svg)}`
}

function productCover(productId: string | null, label: string) {
  const id = (productId ?? 'unknown').replace(/[^a-zA-Z0-9_-]/g, '').slice(0, 16) || 'unknown'
  const seed = Array.from(id).reduce((acc, ch) => acc + ch.charCodeAt(0), 0)
  const hueA = seed % 360
  const hueB = (hueA + 48) % 360
  const title = (label || productId || '商品').slice(0, 18)
  const svg = `<?xml version="1.0" encoding="UTF-8"?>
<svg xmlns="http://www.w3.org/2000/svg" width="1200" height="750" viewBox="0 0 1200 750">
  <defs>
    <linearGradient id="g" x1="0" y1="0" x2="1" y2="1">
      <stop offset="0%" stop-color="hsl(${hueA} 85% 55%)"/>
      <stop offset="100%" stop-color="hsl(${hueB} 85% 52%)"/>
    </linearGradient>
    <filter id="grain">
      <feTurbulence type="fractalNoise" baseFrequency="0.9" numOctaves="2" stitchTiles="stitch"/>
      <feColorMatrix type="saturate" values="0"/>
      <feComponentTransfer>
        <feFuncA type="table" tableValues="0 0.12"/>
      </feComponentTransfer>
    </filter>
  </defs>
  <rect width="1200" height="750" fill="url(#g)"/>
  <rect width="1200" height="750" filter="url(#grain)" opacity="0.35"/>
  <circle cx="980" cy="160" r="170" fill="rgba(255,255,255,0.18)"/>
  <circle cx="1030" cy="210" r="120" fill="rgba(255,255,255,0.12)"/>
  <circle cx="150" cy="620" r="240" fill="rgba(0,0,0,0.10)"/>
  <text x="64" y="120" font-family="ui-sans-serif, system-ui, -apple-system, Segoe UI, Roboto, Helvetica, Arial"
        font-size="42" font-weight="700" fill="rgba(255,255,255,0.92)">${title.replace(/&/g, '&amp;').replace(/</g, '&lt;')}</text>
  <text x="64" y="170" font-family="ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, 'Liberation Mono', 'Courier New', monospace"
        font-size="22" font-weight="600" fill="rgba(255,255,255,0.80)">id: ${id}</text>
</svg>`
  return svgDataUrl(svg)
}

function statusTag(status: string) {
  if (status === 'COMPLETED') return <Tag color="green">已完成</Tag>
  if (status === 'REFUNDED') return <Tag color="default">已退款</Tag>
  if (status === 'FAILED') return <Tag color="red">失败</Tag>
  if (status === 'PENDING') return <Tag color="gold">处理中</Tag>
  return <Tag>{status}</Tag>
}

export default function BackpackPage() {
  const [msgApi, ctx] = message.useMessage()
  const [items, setItems] = useState<InventoryItem[]>([])
  const [loading, setLoading] = useState(true)

  const skeletonItems = useMemo(() => Array.from({ length: 8 }, (_, i) => ({ key: `sk-${i}` })), [])

  useEffect(() => {
    let cancelled = false
    setLoading(true)
    void api
      .get<InventoryItem[]>('/api/inventory')
      .then(
        (res) => {
          if (!cancelled) setItems(res.data ?? [])
        },
        (e) => {
          const m = getApiErrorMessage(e)
          if (m) msgApi.error(m)
          if (!cancelled) setItems([])
        },
      )
      .finally(() => {
        if (!cancelled) setLoading(false)
      })
    return () => {
      cancelled = true
    }
  }, [msgApi])

  return (
    <div style={{ maxWidth: 1100, margin: '40px auto' }}>
      {ctx}
      <Space direction="vertical" size={12} style={{ width: '100%' }}>
        <div style={{ display: 'flex', alignItems: 'baseline', justifyContent: 'space-between', gap: 16 }}>
          <div>
            <Typography.Title level={3} style={{ marginBottom: 0 }}>
              背包
            </Typography.Title>
            <Typography.Text type="secondary">已购商品（仅展示已完成订单）。</Typography.Text>
          </div>
          <Typography.Text type="secondary">共 {loading ? '—' : items.length} 件</Typography.Text>
        </div>

        {loading ? (
          <Row gutter={[16, 16]}>
            {skeletonItems.map((s) => (
              <Col key={s.key} xs={24} sm={12} md={12} lg={6} xl={6}>
                <Card style={{ borderRadius: 14, overflow: 'hidden' }}>
                  <Skeleton.Image active style={{ width: '100%', height: 150 }} />
                  <div style={{ marginTop: 12 }}>
                    <Skeleton active paragraph={{ rows: 2 }} title={{ width: '70%' }} />
                  </div>
                </Card>
              </Col>
            ))}
          </Row>
        ) : items.length === 0 ? (
          <Card style={{ borderRadius: 14 }}>
            <Typography.Text type="secondary">暂无已购商品。去「购买商品」下单后会出现在这里。</Typography.Text>
          </Card>
        ) : (
          <Row gutter={[16, 16]}>
            {items.map((it) => (
              <Col key={it.purchaseId} xs={24} sm={12} md={12} lg={6} xl={6}>
                <Badge.Ribbon text="已购" color="blue">
                  <Card
                    hoverable
                    style={{ borderRadius: 14, overflow: 'hidden' }}
                    cover={
                      <img
                        src={productCover(it.productId, it.productLabel)}
                        alt={it.productLabel}
                        style={{ width: '100%', height: 150, objectFit: 'cover' }}
                      />
                    }
                  >
                    <Space direction="vertical" size={8} style={{ width: '100%' }}>
                      <div style={{ display: 'flex', justifyContent: 'space-between', gap: 12 }}>
                        <Typography.Text strong style={{ display: 'block' }}>
                          {it.productLabel}
                        </Typography.Text>
                        {statusTag(it.status)}
                      </div>

                      <div style={{ display: 'flex', justifyContent: 'space-between', gap: 12 }}>
                        <Typography.Text style={{ fontSize: 18, fontWeight: 700 }}>{it.amountYuan} 元</Typography.Text>
                        <Typography.Text type="secondary" style={{ fontSize: 12 }}>
                          {it.productId ?? '-'}
                        </Typography.Text>
                      </div>

                      <Typography.Text type="secondary" style={{ fontSize: 12 }}>
                        购买时间：{new Date(it.purchasedAt).toLocaleString()}
                      </Typography.Text>
                    </Space>
                  </Card>
                </Badge.Ribbon>
              </Col>
            ))}
          </Row>
        )}
      </Space>
    </div>
  )
}

