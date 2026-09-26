import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import { resolve } from 'path'
import { fileURLToPath } from 'url'

const __dirname = fileURLToPath(new URL('.', import.meta.url))

export default defineConfig({
  plugins: [vue()],
  server: {
    port: 5173,
    host: true,
    proxy: {
      '/api': { target: 'http://localhost:8099', changeOrigin: true },
      '/ws': { target: 'ws://localhost:8099', ws: true },
      '/uploads': { target: 'http://localhost:8099', changeOrigin: true }
    }
  },
  resolve: { alias: { '@': resolve(__dirname, 'src') } }
})
