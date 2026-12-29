import path from 'node:path';
import { fileURLToPath } from 'node:url';
import react from '@vitejs/plugin-react';
import { defineConfig } from 'vite';

const LIVE_DEMO_DIRECTORY = path.dirname(fileURLToPath(import.meta.url));
const REPOSITORY_ROOT = path.resolve(LIVE_DEMO_DIRECTORY, '..', '..');

// Builds the static live demo into demo/site: the real dashboard (frontend/src, unmodified) on an
// in-page sample backend, plus the guided tour around it. Relative asset paths (base './') let the
// folder be served from any URL, for example inside a portfolio iframe.
export default defineConfig({
  root: LIVE_DEMO_DIRECTORY,
  base: './',
  plugins: [react()],
  // One React for both the demo entry and the dashboard sources in frontend/.
  resolve: { dedupe: ['react', 'react-dom'] },
  server: { fs: { allow: [REPOSITORY_ROOT] } },
  build: {
    outDir: path.resolve(LIVE_DEMO_DIRECTORY, '..', 'site'),
    emptyOutDir: true,
    rollupOptions: {
      input: {
        tour: path.resolve(LIVE_DEMO_DIRECTORY, 'index.html'),
        app: path.resolve(LIVE_DEMO_DIRECTORY, 'app.html'),
      },
    },
  },
});
