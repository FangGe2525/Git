import { defineConfig, type Plugin } from 'vite'
import vue from '@vitejs/plugin-vue'

/**
 * Vant 图标字体的 woff2 已内联为 data URL，但 CSS 里还保留了一个阿里 CDN 的 woff 兜底。
 * 去掉远程兜底，避免 CSP 拦截和离线环境下的外部请求。
 */
function stripVantRemoteFont(): Plugin {
  return {
    name: 'strip-vant-remote-font',
    enforce: 'post',
    generateBundle(_options, bundle) {
      for (const file of Object.values(bundle)) {
        if (file.type === 'asset' && file.fileName.endsWith('.css')) {
          file.source = String(file.source).replace(
            /,\s*url\([^)]*alicdn\.com[^)]*\)(?:\s*format\([^)]*\))?/g,
            ''
          )
        }
      }
    }
  }
}

// 移动端挂在 /m 路径下，与 admin-web 的 /admin 区分
export default defineConfig({
  base: '/m/',
  plugins: [vue(), stripVantRemoteFont()],
  server: {
    port: 5174,
    proxy: {
      '/api': {
        target: 'http://127.0.0.1:8080',
        changeOrigin: true
      },
      '/uploads': {
        target: 'http://127.0.0.1:8080',
        changeOrigin: true
      },
      '/sse': {
        target: 'http://127.0.0.1:8080',
        changeOrigin: true
      }
    }
  }
})
