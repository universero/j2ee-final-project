import type { Router } from 'vue-router'
import { activityDemoMode } from '@/services/myActivities'
import { hasDemoSession } from '@/services/session'

export function installRouteGuards(router: Router) {
  router.beforeEach((to) => {
    if (activityDemoMode && to.meta.requiresLogin && !hasDemoSession()) {
      return { path: '/login', query: { redirect: to.fullPath } }
    }
  })
}
