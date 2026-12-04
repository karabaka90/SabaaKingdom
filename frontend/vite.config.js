import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  // '/' par défaut (Render, local) ; la démo GitHub Pages définit VITE_BASE=/<nom-du-dépôt>/.
  base: process.env.VITE_BASE || '/',
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      // TASSBI7 : WebSocket STOMP natif (signaux de groupe). Doit rester AVANT '/api' (premier contexte qui correspond).
      '/api/tassbi7/ws': { target: 'http://localhost:8080', changeOrigin: false, ws: true },
      // Doit correspondre à server.port dans backend application.yml (défaut 8080)
      // Génération 20 questions (OpenAI) peut dépasser 60s — éviter ECONNRESET côté proxy
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true,
        timeout: 180000,
        proxyTimeout: 180000,
      },
      '/ws': { target: 'http://localhost:8080', changeOrigin: true },
      // Console H2 (base embarquée) — même origine que le front si tu ouvres http://localhost:5173/h2-console
      '/h2-console': {
        target: 'http://localhost:8080',
        changeOrigin: true,
        ws: true,
      },
      '/db': { target: 'http://localhost:8080', changeOrigin: true },
    },
  },
});
