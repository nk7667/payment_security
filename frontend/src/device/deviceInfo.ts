function getOrCreateInstallId(): string {
  const key = 'paysec.installId'
  const existing = localStorage.getItem(key)
  if (existing) return existing
  const id = crypto.randomUUID()
  localStorage.setItem(key, id)
  return id
}

export function getDeviceInfo(): string {
  const installId = getOrCreateInstallId()
  const tz = Intl.DateTimeFormat().resolvedOptions().timeZone || 'unknown'
  const ua = navigator.userAgent
  const lang = navigator.language
  const screenInfo = `${window.screen?.width ?? 0}x${window.screen?.height ?? 0}`
  return `installId=${installId};tz=${tz};lang=${lang};ua=${ua};screen=${screenInfo}`
}

