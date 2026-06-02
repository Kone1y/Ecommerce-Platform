import type { Router } from 'vue-router'
import { useUserStore } from '@/stores/user'

export function setupRouterGuards(router: Router) {
  router.beforeEach((to, _from, next) => {
    // 更新页面标题
    document.title = `${to.meta.title || 'B2C商城'} - B2C电商平台`

    const userStore = useUserStore()
    userStore.restoreSession()

    // 公开页面直接放行
    if (to.meta.public) {
      next()
      return
    }

    // 需要登录但未登录 → 跳转登录
    if (to.meta.requiresAuth && !userStore.isLoggedIn) {
      next({ path: '/login', query: { redirect: to.fullPath } })
      return
    }

    // 需要管理员权限
    if (to.meta.requiresAdmin && !userStore.isAdmin) {
      next('/')
      return
    }

    next()
  })
}
