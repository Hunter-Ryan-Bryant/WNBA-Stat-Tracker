/// <reference types="vitest/config" />
import tailwindcss from '@tailwindcss/vite';
import react from '@vitejs/plugin-react';
import { defineConfig } from 'vite';

// In development the API runs on :8080 (`./mvnw spring-boot:run` in backend/). Proxying /api keeps
// the browser on one origin, so no CORS setup is needed locally; `vite preview` (used by the
// end-to-end tests) proxies the same way. Production builds call the API at VITE_API_BASE_URL
// instead (see src/api/client.ts).
const proxy = { '/api': 'http://localhost:8080' };

export default defineConfig({
  plugins: [react(), tailwindcss()],
  server: { port: 5173, proxy },
  preview: { port: 4173, proxy },
  test: {
    include: ['src/**/*.test.{ts,tsx}'],
    environment: 'jsdom',
    setupFiles: ['./src/test/setup.ts'],
    css: false,
  },
});
