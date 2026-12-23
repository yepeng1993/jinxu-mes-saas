import { defineConfig, loadEnv } from 'vite'
import vue from '@vitejs/plugin-vue'
import AutoImport from 'unplugin-auto-import/vite'
import Components from 'unplugin-vue-components/vite'
import { ElementPlusResolver } from 'unplugin-vue-components/resolvers'
import { fileURLToPath } from 'node:url'

/**
 * 金序 MES 前端 Vite 配置
 * - /*       → 后台管理端
 * - /h5/*    → 工人 H5 端（同工程，按路由分发）
 * - /api/*   → 反向代理到后端 Spring Boot
 *
 * 注：工程为 ESM（package.json "type": "module"），配置以 .mjs 原样加载，
 * 因此使用 import.meta.url 解析路径，不使用 CommonJS 的 __dirname。
 */
export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '')
  return {
    plugins: [
      vue(),
      // main.js 已引入 element-plus/dist/index.css 全量样式，
      // 故关闭按需样式注入，避免其异步 chunk 覆盖 styles/global.scss 的主题定制。
      AutoImport({ resolvers: [ElementPlusResolver({ importStyle: false })] }),
      Components({ resolvers: [ElementPlusResolver({ importStyle: false })] })
    ],
    resolve: {
      alias: { '@': fileURLToPath(new URL('./src', import.meta.url)) }
    },
    server: {
      port: 5173,
      host: true,
      proxy: {
        '/api': {
          target: env.VITE_PROXY_TARGET || 'http://localhost:8080',
          changeOrigin: true
        }
      }
    },
    build: {
      outDir: 'dist',
      sourcemap: false
    }
  }
})
