import { defineConfig, loadEnv } from "vite";
import react from "@vitejs/plugin-react";

// Vite config.
// The Spring Boot server sends no CORS headers (and must not be changed), so in development the
// browser talks to Vite itself and Vite forwards every /api request to the backend.
// Leave VITE_API_URL empty to use this proxy; VITE_PROXY_TARGET tells the proxy where the backend is.
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), "");
  const target = env.VITE_PROXY_TARGET || "http://localhost:8080";
  const proxy = { "/api": { target, changeOrigin: true } };
  return {
    plugins: [react()],
    server: { port: 5173, proxy },
    preview: { port: 4173, proxy },
  };
});

