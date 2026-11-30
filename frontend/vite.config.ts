import { existsSync, readFileSync } from 'node:fs';
import { defineConfig } from 'vite';
import type { ProxyOptions } from 'vite';
import react from '@vitejs/plugin-react';

const SEARCH_SERVICE_URL = process.env.SEARCH_SERVICE_URL ?? 'http://localhost:8082';
const INGESTION_SERVICE_URL = process.env.INGESTION_SERVICE_URL ?? 'http://localhost:8081';

const DEV_INGESTION_TOKEN_FILE = process.env.ESUENA_DEV_INGESTION_TOKEN_FILE ?? '';

function readDevIngestionTokenIfPresent(): string | null {
  if (DEV_INGESTION_TOKEN_FILE === '' || !existsSync(DEV_INGESTION_TOKEN_FILE)) {
    return null;
  }
  const token = readFileSync(DEV_INGESTION_TOKEN_FILE, 'utf8').trim();
  if (token === '') {
    return null;
  }
  return token;
}

function buildIngestionProxy(): ProxyOptions {
  const ingestionProxy: ProxyOptions = { target: INGESTION_SERVICE_URL, changeOrigin: true };
  const devToken = readDevIngestionTokenIfPresent();
  if (devToken !== null) {
    ingestionProxy.headers = { Authorization: `Bearer ${devToken}` };
  }
  return ingestionProxy;
}

export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: {
      '/api/ingestions': buildIngestionProxy(),
      '/api': { target: SEARCH_SERVICE_URL, changeOrigin: true },
    },
  },
});
