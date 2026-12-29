import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

const SEARCH_SERVICE_URL = process.env.SEARCH_SERVICE_URL ?? 'http://localhost:8082';
const INGESTION_SERVICE_URL = process.env.INGESTION_SERVICE_URL ?? 'http://localhost:8081';

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/api/ingestions': { target: INGESTION_SERVICE_URL, changeOrigin: true },
      '/api': { target: SEARCH_SERVICE_URL, changeOrigin: true },
    },
  },
});
