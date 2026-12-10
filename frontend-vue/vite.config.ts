import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

const rewrite = (path: string) => path.replace(/^\/(tests-api|launcher-api|orchestrator-api|hub-api|agent-api)/, '')

export default defineConfig({
  plugins: [vue()],
  server: {
    port: 8094,
    proxy: {
      '/api': 'http://localhost:8090',
      '/tests-api': { target: 'http://localhost:8090', rewrite },
      '/launcher-api': { target: 'http://localhost:8090', rewrite },
      '/orchestrator-api': { target: 'http://localhost:8095', rewrite },
      '/hub-api': { target: 'http://localhost:8098', rewrite },
      '/agent-api': { target: 'http://localhost:8096', rewrite },
    },
  },
})
