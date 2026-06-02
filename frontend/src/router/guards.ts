import type { Router } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { useNotificationStore } from '@/stores/notification'

export function setupRouterGuards(router: Router) {
  router.beforeEach((to, _from, next) => {
    document.title = `${to.meta.title || 'B2C商城'} - B2C电商平台`

    const userStore = useUserStore()
    userStore.restoreSession()

    if (to.meta.public) {
      next()
      return
    }

    if (to.meta.requiresAuth && !userStore.isLoggedIn) {
      next({ path: '/login', query: { redirect: to.fullPath } })
      return
    }

    if (to.meta.requiresAdmin && !userStore.isAdmin) {
      next('/')
      return
    }

    next()
  })

  router.afterEach(() => {
    const userStore = useUserStore()
    const notificationStore = useNotificationStore()

    if (userStore.isLoggedIn && !notificationStore.connecting) {
      notificationStore.connect()
    }
  })
}
