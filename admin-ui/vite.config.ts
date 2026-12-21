import { fileURLToPath, URL } from 'node:url'
import fs from 'node:fs'
import path from 'node:path'
import { defineConfig, loadEnv } from 'vite'
import vue from '@vitejs/plugin-vue'
import AutoImport from 'unplugin-auto-import/vite'
import Components from 'unplugin-vue-components/vite'
import { ElementPlusResolver } from 'unplugin-vue-components/resolvers'

/**
 * element-plus 组件样式由 unplugin-vue-components 按需注入，依赖扫描器看不到，
 * 开发环境冷启动后首次进入页面会触发运行期依赖重建（504）导致白屏。
 * 这里按已安装包的组件目录生成显式的样式依赖列表，交给 Vite 启动时一次性预构建。
 */
function getElementPlusStyleDeps(): string[] {
  const componentsDir = fileURLToPath(
    new URL('./node_modules/element-plus/es/components', import.meta.url)
  )
  if (!fs.existsSync(componentsDir)) {
    return []
  }
  return fs
    .readdirSync(componentsDir)
    .filter((name) => fs.existsSync(path.join(componentsDir, name, 'style', 'css.mjs')))
    .map((name) => `element-plus/es/components/${name}/style/css`)
}

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '')
  const baseApi = env.VITE_APP_BASE_API || '/dev-api'
  const proxyTarget =
    env.VITE_PROXY_TARGET || process.env.VUE_APP_PROXY_TARGET || 'http://127.0.0.1:8080'

  return {
    plugins: [
      vue(),
      AutoImport({
        imports: ['vue', 'vue-router', 'pinia'],
        resolvers: [ElementPlusResolver()],
        dts: 'src/types/auto-imports.d.ts',
        eslintrc: { enabled: false },
      }),
      Components({
        resolvers: [ElementPlusResolver()],
        dirs: ['src/components'],
        dts: 'src/types/components.d.ts',
      }),
    ],
    resolve: {
      alias: {
        '@': fileURLToPath(new URL('./src', import.meta.url)),
      },
    },
    optimizeDeps: {
      include: getElementPlusStyleDeps(),
    },
    server: {
      host: '0.0.0.0',
      port: Number(env.VITE_PORT || 5173),
      proxy: {
        [baseApi]: {
          target: proxyTarget,
          changeOrigin: true,
          ws: true,
          rewrite: (path: string) => path.replace(new RegExp(`^${baseApi}`), ''),
        },
        '^/v3/api-docs/(.*)': {
          target: proxyTarget,
          changeOrigin: true,
        },
      },
    },
    build: {
      outDir: 'dist',
      assetsDir: 'static',
      sourcemap: false,
    },
  }
})
