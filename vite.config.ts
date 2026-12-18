import tailwindcss from '@tailwindcss/vite';
import vue from '@vitejs/plugin-vue';
import * as fs from 'fs';
import path from 'path';
import { defineConfig, loadEnv } from 'vite';

export default defineConfig(({ command, mode }) => {
  // Only the dev server reads the upstream address and local certificate paths.
  const env = loadEnv(mode, __dirname, ['JW_', 'VITE_USE_HTTPS', 'DISABLE_HMR']);
  const port = Number(env.JW_WEB_PORT || 5173);
  if (!Number.isInteger(port) || port < 1 || port > 65535) {
    throw new Error('JW_WEB_PORT 应为 1 至 65535 的整数。');
  }
  const target = env.JW_BACKEND_URL || 'http://127.0.0.1:8080';
  const useHttps = command === 'serve' && (mode === 'https' || env.VITE_USE_HTTPS === 'true');
  const readPem = (file: string) => {
    const fullPath = path.resolve(__dirname, file);
    if (!fs.existsSync(fullPath)) {
      throw new Error('缺少 HTTPS 证书或私钥。请配置 JW_HTTPS_CERT 和 JW_HTTPS_KEY，或使用本机 HTTP 模式。');
    }
    return fs.readFileSync(fullPath);
  };
  return {
    plugins: [vue(), tailwindcss()],
    define: {
      'import.meta.env.JW_HAS_LANDING_VIDEO': JSON.stringify(
        fs.existsSync(path.resolve(__dirname, 'public/videos/LandingVideo.mp4')),
      ),
    },

    resolve: {
      alias: {
        '@': path.resolve(__dirname, '.'),
      },
    },
    server: {
      hmr: env.DISABLE_HMR !== 'true',
      host: env.JW_WEB_HOST || '127.0.0.1',
      port,
      strictPort: true,
      // The web project shares its root with the backend and inference services.
      watch: {
        ignored: ['**/runtime-data/**', '**/backend/**', '**/inference-service/**', '**/WeChatProjects/**'],
      },
      fs: {
        deny: [
          '.env', '.env.*', '*.{crt,pem,key,pfx,p12}', '**/.git/**',
          '**/backend/**', '**/inference-service/**', '**/WeChatProjects/**',
          '**/scripts/**', '**/runtime-data/**',
        ],
      },
      https: useHttps
        ? {
            key: readPem(env.JW_HTTPS_KEY || 'localhost+2-key.pem'),
            cert: readPem(env.JW_HTTPS_CERT || 'localhost+2.pem'),
          }
        : undefined,
      proxy: {
        '^/(api|uploads|evidence|playback)(/|[?]|$)': {
          target,
          changeOrigin: true,
          secure: true,
        },
      },
    },
  };
});
