import react from '@vitejs/plugin-react'
import { defineConfig, loadEnv } from 'vite'

// https://vite.dev/config/
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '')
  // Em desenvolvimento, o navegador chama a própria origem do Vite e o servidor repassa /api ao API Gateway.
  // Assim as chamadas passam pelo Gateway sem depender de CORS, que o Gateway ainda não configura.
  const gateway = env.VITE_GATEWAY_URL || 'http://localhost:8080'
  return {
    plugins: [react()],
    server: {
      proxy: {
        '/api': { target: gateway, changeOrigin: true },
      },
    },
    preview: {
      proxy: {
        '/api': { target: gateway, changeOrigin: true },
      },
    },
  }
})
