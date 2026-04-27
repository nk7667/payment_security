import axios, { type AxiosError } from 'axios'

export const api = axios.create({
  baseURL: '/',
})

/** 与 {@link ../lib/apiAuthInterceptor.ts} 共用，标记「已触发跳转登录」避免重复 toast */
export const AUTH_REDIRECT_HANDLED_KEY = '__paysecAuthRedirectHandled'

export function setAccessToken(token: string | null) {
  if (token) api.defaults.headers.common.Authorization = `Bearer ${token}`
  else delete api.defaults.headers.common.Authorization
}

export function getApiErrorMessage(err: unknown): string {
  if (axios.isAxiosError(err)) {
    if ((err as AxiosError & Record<string, boolean>)[AUTH_REDIRECT_HANDLED_KEY]) {
      return ''
    }
    const data: any = err.response?.data
    const status = err.response?.status
    if (typeof data?.error === 'string') return friendlyError(data.error)
    // Spring Boot 3+ ProblemDetail / RFC7807：常无顶层 `error` 字段，仅有 title/detail
    if (data && typeof data === 'object' && typeof data.error !== 'string') {
      if (typeof data.detail === 'string') return data.detail
      if (typeof data.title === 'string') return data.title
    }
    if (typeof data?.message === 'string') return data.message
    if (status === 401) {
      return '未授权访问，请重新登录后重试（若仍失败请确认前端代理与后端为同一实例）'
    }
    if (status === 403) {
      return '禁止访问（权限不足或会话无效）'
    }
    if (typeof err.message === 'string') return err.message
    return `http_${status ?? 'error'}`
  }
  if (err instanceof Error) return err.message
  return 'unknown_error'
}

function friendlyError(code: string): string {
  switch (code) {
    case 'bad_credentials':
      return '用户名或密码错误'
    case 'username_taken':
      return '用户名已被占用'
    case 'validation_failed':
      return '参数校验失败（请检查输入长度/必填项）'
    case 'username_invalid':
      return '用户名格式不合法（仅允许字母/数字/下划线，长度3-64）'
    case 'device_mismatch':
      return '设备校验失败（疑似在另一设备使用登录态）'
    case 'refresh_revoked':
      return '登录态已失效，请重新登录'
    case 'timestamp_out_of_range':
      return '请求时间戳异常（可能设备时间不准）'
    case 'nonce_replay':
      return '检测到重放请求（nonce 已被使用）'
    case 'signature_invalid':
      return '签名校验失败（参数可能被篡改）'
    case 'insufficient_funds':
      return '余额不足'
    case 'account_forbidden':
      return '无权使用该账户'
    case 'account_not_found':
      return '账户不存在'
    case 'payee_required':
      return '请填写商户/收款方'
    case 'idempotency_key_required':
      return '缺少幂等键（请重试）'
    case 'idempotency_key_conflict':
      return '幂等键冲突（疑似复用他人请求），请刷新页面后重试'
    case 'idempotency_key_mismatch':
      return '幂等键已使用，但请求参数不一致（疑似篡改或重复提交不同内容）'
    case 'amount_invalid':
    case 'amount_negative':
      return '金额不合法'
    case 'amount_scale_invalid':
      return '金额最多两位小数'
    case 'checkout_order_required':
      return '缺少服务端订单，请先创建订单后再支付'
    case 'checkout_order_not_found':
      return '服务端订单不存在或无权访问'
    case 'checkout_order_expired':
      return '订单已过期，请重新下单'
    case 'checkout_order_already_used':
      return '该订单已支付或已关闭'
    case 'checkout_order_crypto_mismatch':
      return '订单号与加密载荷不一致，请重新创建订单'
    case 'product_unknown':
      return '商品不存在'
    case 'purchase_not_found':
      return '购买记录不存在或无权访问'
    case 'purchase_not_refundable':
      return '当前状态不可退款'
    case 'product_mismatch':
      return '商品与订单不一致'
    case 'amount_must_be_positive':
      return '金额必须大于 0'
    case 'pan_api_disabled':
      return 'PAN 接口已禁用（请使用支付令牌化流程）'
    case 'payment_method_token_not_found':
      return '支付令牌无效或已失效，请重试'
    case 'payment_method_token_forbidden':
      return '支付令牌不属于当前用户'
    case 'payment_method_token_mismatch':
      return '支付令牌与所选银行卡不匹配'
    case 'unauthorized':
      return '请先登录或会话已失效'
    case 'forbidden':
      return '无权执行此操作'
    default:
      return code
  }
}

