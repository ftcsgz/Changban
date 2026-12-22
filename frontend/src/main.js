import { createApp } from 'vue'
import { ElLoading } from 'element-plus'
import 'element-plus/theme-chalk/el-loading.css'
import { message } from '@/utils/feedback'
import App from './App.vue'
import router from './router'
import { registerIcons } from '@/plugins/registerIcons'
import './styles/main.css'
import './styles/global.css'
import './styles/design-system.css'
import './styles/auth-pages.css'
import './styles/public-site.css'
import { uiMode } from '@/utils/uiTools'

uiMode.init()

const app = createApp(App)

app.config.errorHandler = (err, instance, info) => {
  console.error('[Vue]', err, info)
  message.error('页面出现异常，请刷新后重试')
}

app.use(ElLoading)

registerIcons(app)

app.use(router)
app.mount('#app')
