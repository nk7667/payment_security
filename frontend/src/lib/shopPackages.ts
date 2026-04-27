import { api } from './api'

/** 平台默认商户标识（不对用户展示，仅请求体回退用；权威 payee 以订单/商品 API 为准） */
export const DEFAULT_MERCHANT_PAYEE = 'merchant-001'

export type ShopPackage = {
  id: string
  label: string
  /** 元字符串，两位小数（与服务端一致） */
  amountYuan: string
  amountCents: number
  payee: string
}

type ProductApiDto = {
  id: string
  label: string
  amountCents: number
  payee: string
  amountYuan: string
}

export async function fetchShopPackages(): Promise<ShopPackage[]> {
  const { data } = await api.get<ProductApiDto[]>('/api/products')
  return (data ?? []).map((p) => ({
    id: p.id,
    label: p.label,
    amountYuan: p.amountYuan,
    amountCents: p.amountCents,
    payee: p.payee,
  }))
}

export function getPackageById(packages: ShopPackage[], id: string): ShopPackage | undefined {
  return packages.find((p) => p.id === id)
}
