import { base64ToBytes, base64UrlEncode } from './base64url'

function toArrayBuffer(u8: Uint8Array): ArrayBuffer {
  // Ensure ArrayBuffer (not SharedArrayBuffer) for WebCrypto typings
  return u8.slice().buffer as ArrayBuffer
}

export async function importRsaOaepPublicKeyFromDerBase64(derB64: string) {
  const der = base64ToBytes(derB64)
  return await crypto.subtle.importKey(
    'spki',
    toArrayBuffer(der),
    { name: 'RSA-OAEP', hash: 'SHA-256' },
    false,
    ['encrypt'],
  )
}

export async function rsaOaepEncrypt(publicKey: CryptoKey, data: Uint8Array) {
  const enc = await crypto.subtle.encrypt(
    { name: 'RSA-OAEP' },
    publicKey,
    toArrayBuffer(data),
  )
  return base64UrlEncode(enc)
}

export async function aesGcmEncrypt(
  keyBytes: Uint8Array,
  plaintextUtf8: string,
  aadUtf8: string,
) {
  const key = await crypto.subtle.importKey('raw', toArrayBuffer(keyBytes), 'AES-GCM', false, ['encrypt'])
  const iv = crypto.getRandomValues(new Uint8Array(12))
  const pt = new TextEncoder().encode(plaintextUtf8)
  const aad = new TextEncoder().encode(aadUtf8)
  const ct = await crypto.subtle.encrypt(
    { name: 'AES-GCM', iv, additionalData: aad, tagLength: 128 },
    key,
    toArrayBuffer(pt),
  )
  return {
    ivB64Url: base64UrlEncode(iv),
    ciphertextB64Url: base64UrlEncode(ct), // includes tag at end (WebCrypto format)
  }
}

export async function hmacSha256SignBase64Url(keyBytes: Uint8Array, message: string) {
  const key = await crypto.subtle.importKey(
    'raw',
    toArrayBuffer(keyBytes),
    { name: 'HMAC', hash: 'SHA-256' },
    false,
    ['sign'],
  )
  const msg = new TextEncoder().encode(message)
  const sig = await crypto.subtle.sign(
    'HMAC',
    key,
    toArrayBuffer(msg),
  )
  return base64UrlEncode(sig)
}

export function canonicalizeTxParams(params: Record<string, string>) {
  const keys = Object.keys(params).sort()
  const usp = new URLSearchParams()
  for (const k of keys) usp.append(k, params[k] ?? '')
  // URLSearchParams uses RFC3986-ish encoding; matches backend URLEncoder for our limited charset set
  return usp.toString()
}

