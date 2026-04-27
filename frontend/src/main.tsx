import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import 'antd/dist/reset.css'
import './index.css'
import './motion.css'
import { hydrateAuth } from './auth/authStore'
import { BrowserRouter } from 'react-router-dom'
import './lib/apiAuthInterceptor'
import AppRouter from './router.tsx'

hydrateAuth()

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <BrowserRouter>
      <AppRouter />
    </BrowserRouter>
  </StrictMode>,
)
