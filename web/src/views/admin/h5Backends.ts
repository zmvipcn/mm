import { markRaw, type Component } from 'vue'
import AdminMiniSignup from './AdminMiniSignup.vue'

export interface H5BackendModule {
  key: string
  appId: string
  name: string
  description: string
  component: Component
}

// H5 小程序后台注册表：新增一个小程序后台时在这里追加一项，就会出现在「小程序后台」列表里。
export const h5BackendModules: H5BackendModule[] = [
  {
    key: 'signup',
    appId: 'signup',
    name: '活动报名',
    description: '活动创建、报名名单与数据管理',
    component: markRaw(AdminMiniSignup)
  }
]
