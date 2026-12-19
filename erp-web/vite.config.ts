import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      // 转发到 agent 服务，避免浏览器跨域
      '/agent': {
        target: 'http://localhost:8083',
        changeOrigin: true,
      },
    },
  },
});
