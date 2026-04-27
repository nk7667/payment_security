import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
import basicSsl from '@vitejs/plugin-basic-ssl'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react(), basicSsl()],
  server: {
    /** 监听 0.0.0.0，便于局域网/虚拟机通过「宿主机 IP:端口」访问开发服务器 */
    host: true,
    port: 5173,
    https: {},
    proxy: {
      '/api': {
        // 与 backend/src/main/resources/application.properties 中 server.port 一致（若改端口请同步此处）
        target: 'https://localhost:8443',
        changeOrigin: true,
        secure: false,
      },
    },
  },
})
