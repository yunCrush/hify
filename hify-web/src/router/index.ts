import { createRouter, createWebHistory, type RouteRecordRaw } from 'vue-router'

const routes: RouteRecordRaw[] = [
  {
    path: '/',
    redirect: '/providers',
  },
  {
    path: '/providers',
    name: 'providers',
    component: () => import('@/views/provider/ProviderList.vue'),
    meta: { title: '模型管理 - Hify' },
  },
  {
    path: '/agents',
    name: 'agents',
    component: () => import('@/views/AgentList.vue'),
    meta: { title: 'Agent 管理 - Hify' },
  },
  {
    path: '/chat',
    name: 'chat',
    component: () => import('@/views/ChatList.vue'),
    meta: { title: '对话 - Hify' },
  },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

router.beforeEach((to) => {
  if (to.meta?.title) {
    document.title = to.meta.title as string
  }
})

export default router
