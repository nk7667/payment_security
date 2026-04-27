/**
 * 端到端：注册 → 建户 → pkg-1 下单 → 令牌化 / RSA 公钥 → 构造 HMAC+加密 → POST /api/purchases
 *
 * 用法（本地自签 HTTPS）：
 *   set NODE_TLS_REJECT_UNAUTHORIZED=0
 *   node scripts/e2e-paid-purchase.mjs
 *
 * 可选环境变量：E2E_PASSWORD（≥8 位，符合注册校验）；未设置则每次运行随机生成，不在仓库里写死口令。
 *
 * 说明：前端商城走 Vite 代理到同一后端；本脚本直连 https://localhost:8443。
 * JSON 中加密载荷字段可用 `secure`（别名）或 `paymentProof`（主名），与后端 PurchaseRequest 一致。
 */
process.env.NODE_TLS_REJECT_UNAUTHORIZED = '0'

import crypto from 'node:crypto'

const BASE = process.env.PAYSEC_API_BASE ?? 'https://localhost:8443'

function base64UrlEncode(buf) {
  return Buffer.from(buf).toString('base64').replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/g, '')
}

function parseJwtSub(jwt) {
  const p = jwt.split('.')[1]
  const pad = p.length % 4 ? '='.repeat(4 - (p.length % 4)) : ''
  const json = Buffer.from(p.replace(/-/g, '+').replace(/_/g, '/') + pad, 'base64').toString('utf8')
  return JSON.parse(json).sub
}

async function importRsaSpki(derB64) {
  const der = Buffer.from(derB64, 'base64')
  return crypto.subtle.importKey('spki', der, { name: 'RSA-OAEP', hash: 'SHA-256' }, false, ['encrypt'])
}

async function rsaOaepEncrypt(publicKey, data) {
  const enc = await crypto.subtle.encrypt({ name: 'RSA-OAEP' }, publicKey, data)
  return base64UrlEncode(new Uint8Array(enc))
}

async function aesGcmEncrypt(keyBytes, plaintextUtf8, aadUtf8) {
  const key = await crypto.subtle.importKey('raw', keyBytes, 'AES-GCM', false, ['encrypt'])
  const iv = crypto.getRandomValues(new Uint8Array(12))
  const pt = new TextEncoder().encode(plaintextUtf8)
  const aad = new TextEncoder().encode(aadUtf8)
  const ct = await crypto.subtle.encrypt(
    { name: 'AES-GCM', iv, additionalData: aad, tagLength: 128 },
    key,
    pt,
  )
  return { ivB64Url: base64UrlEncode(iv), ciphertextB64Url: base64UrlEncode(new Uint8Array(ct)) }
}

async function hmacSha256SignBase64Url(keyBytes, message) {
  const key = await crypto.subtle.importKey('raw', keyBytes, { name: 'HMAC', hash: 'SHA-256' }, false, ['sign'])
  const sig = await crypto.subtle.sign('HMAC', key, new TextEncoder().encode(message))
  return base64UrlEncode(new Uint8Array(sig))
}

function canonicalizeTxParams(params) {
  const keys = Object.keys(params).sort()
  const usp = new URLSearchParams()
  for (const k of keys) usp.append(k, params[k] ?? '')
  return usp.toString()
}

async function main() {
  const username = `e2e_${crypto.randomBytes(4).toString('hex')}`
  const password =
    process.env.E2E_PASSWORD?.trim() || `e2e${crypto.randomBytes(12).toString('hex')}`
  const reg = await fetch(`${BASE}/api/auth/register`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      username,
      password,
      deviceInfo: 'installId=node;tz=Asia;lang=zh;ua=e2e;screen=1920x1080',
    }),
  })
  if (!reg.ok) throw new Error(`register ${reg.status} ${await reg.text()}`)
  const tokens = await reg.json()
  const access = tokens.accessToken
  const txKid = tokens.txKid
  const txKeyBytes = new Uint8Array(Buffer.from(tokens.txHmacKeyB64Url, 'base64url'))
  const userId = parseJwtSub(access)
  const auth = { Authorization: `Bearer ${access}` }

  const accRes = await fetch(`${BASE}/api/accounts`, {
    method: 'POST',
    headers: { ...auth, 'Content-Type': 'application/json' },
    body: JSON.stringify({ name: 'E2EWallet', initialAmount: '100.00' }),
  })
  if (!accRes.ok) throw new Error(`create account ${accRes.status} ${await accRes.text()}`)
  const created = await accRes.json()
  const accountId = created.id
  const cardId = created.bankCards[0].id

  const ordRes = await fetch(`${BASE}/api/orders`, {
    method: 'POST',
    headers: { ...auth, 'Content-Type': 'application/json' },
    body: JSON.stringify({ productId: 'pkg-1' }),
  })
  if (!ordRes.ok) throw new Error(`order ${ordRes.status} ${await ordRes.text()}`)
  const ord = await ordRes.json()

  const tokRes = await fetch(`${BASE}/api/payment-methods/tokenize`, {
    method: 'POST',
    headers: { ...auth, 'Content-Type': 'application/json' },
    body: JSON.stringify({ accountId, bankCardId: cardId }),
  })
  if (!tokRes.ok) throw new Error(`tokenize ${tokRes.status} ${await tokRes.text()}`)
  const tokJson = await tokRes.json()

  const pkRes = await fetch(`${BASE}/api/keys/rsa-public`, { headers: auth })
  if (!pkRes.ok) throw new Error(`rsa-public ${pkRes.status}`)
  const pkJson = await pkRes.json()

  const rsaPk = await importRsaSpki(pkJson.publicKey)
  const orderId = ord.orderId
  const timestamp = Date.now()
  const nonce = crypto.getRandomValues(new Uint8Array(16))
  const nonceHex = [...nonce].map((b) => b.toString(16).padStart(2, '0')).join('')
  const aad = `orderId=${orderId}&userId=${userId}&timestamp=${timestamp}`
  const aesKey = crypto.getRandomValues(new Uint8Array(32))
  const sensitiveJson = JSON.stringify({ paymentMethodToken: tokJson.token })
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

  const idempotencyKey = crypto.randomUUID().replace(/-/g, '')
  const body = {
    accountId,
    payee: ord.payee,
    amount: ord.amountYuan,
    idempotencyKey,
    productId: ord.productId,
    bankCardId: cardId,
    checkoutOrderId: orderId,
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

  const purRes = await fetch(`${BASE}/api/purchases`, {
    method: 'POST',
    headers: { ...auth, 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  })
  const text = await purRes.text()
  console.log('POST /api/purchases (fetch)', purRes.status, text)
  if (!purRes.ok) {
    console.error(
      '若此处非 200：请用浏览器在 /shop 走完整付费流程验证；并确认本机直连后端与前端代理为同一实例。',
    )
    process.exit(1)
  }
  console.log('e2e paid purchase (pkg-1) OK')
}

main().catch((e) => {
  console.error(e)
  process.exit(1)
})
