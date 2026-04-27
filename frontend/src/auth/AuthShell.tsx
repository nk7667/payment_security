import { Typography } from 'antd'
import type { ReactNode } from 'react'
import './authShell.css'

export default function AuthShell({
  title,
  subtitle,
  children,
}: {
  title: string
  subtitle?: string
  children: ReactNode
}) {
  return (
    <div className="paysec-auth">
      <div className="paysec-auth__bg" aria-hidden />
      <div className="paysec-auth__wrap">
        <div className="paysec-auth__header">
          <div className="paysec-auth__brand">PaySec</div>
          <Typography.Title level={2} style={{ margin: 0, letterSpacing: -0.3 }}>
            {title}
          </Typography.Title>
          {subtitle ? <Typography.Text type="secondary">{subtitle}</Typography.Text> : null}
        </div>
        <div className="paysec-auth__card">{children}</div>
      </div>
    </div>
  )
}

