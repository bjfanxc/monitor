import { createApp } from 'vue'
import { pinia } from '@/stores'
import { useThemeStore } from '@/stores/theme'
import App from './App.vue'
import router from './router'
import { setupDirectives } from './directives'
import '@/permission'
import 'element-plus/theme-chalk/dark/css-vars.css'
import 'element-plus/es/components/message/style/css'
import 'element-plus/es/components/message-box/style/css'
import 'element-plus/es/components/notification/style/css'
import 'element-plus/es/components/loading/style/css'
import './styles/tailwind.css'
import './styles/index.scss'

useThemeStore(pinia).initTheme()

const app = createApp(App)

app.use(pinia)
app.use(router)
setupDirectives(app)

app.mount('#app')
