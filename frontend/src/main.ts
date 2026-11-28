import { createApp } from 'vue'
import { createPinia } from 'pinia'

import App from './App.vue'
import router from './router'
import '@/assets/styles/style.css'

const app = createApp(App) // 创建Vue应用

app.use(createPinia()) // 注册 Pinia 状态管理
app.use(router) // 注册 Vue Router

app.mount('#app') // 挂载应用
