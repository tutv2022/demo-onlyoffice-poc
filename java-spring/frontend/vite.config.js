import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig({
  plugins: [react()],
  server: {
    port: 3000,
    proxy: {
      '/api': {
        target: 'http://localhost:4000',
        changeOrigin: true,
        // Don't rewrite - keep /api prefix so backend receives /api/editor
      }
    }
  },
  build: {
    outDir: 'dist',
    assetsDir: 'assets',
    // Copy public folder contents to dist root
    copyPublicDir: true
  },
  publicDir: 'public',
  cacheDir: '.vite-cache' // Use a cache directory outside node_modules to avoid permission issues
});

