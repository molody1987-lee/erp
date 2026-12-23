import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  plugins: [react()],
  server: {
    // 固定 IPv4 回环：本机 localhost 同时解析到 ::1 与 127.0.0.1，
    // 只绑 ::1 时浏览器可能连到占用 5173 的其它应用
    host: '127.0.0.1',
    port: 5173,
    proxy: {
      // 转发到 agent 服务，避免浏览器跨域（agent 的 context-path 为 /agent）
      '/agent': {
        target: 'http://127.0.0.1:8083',
        changeOrigin: true,
      },
    },
  },
});
