import { activityReturnPath } from '@/utils/activityNavigation'
import { accountBackend, accountRequest } from '@/services/account'
import type { Router } from 'vue-router'
import { activityDemoMode } from '@/services/myActivities'
import { hasDemoSession } from '@/services/session'

export function installRouteGuards(router: Router) {
  router.beforeEach(async (to, from) => {
    if (
      to.name === 'activity-detail' &&
      !to.query.returnTo &&
      from.name &&
      from.name !== 'activity-detail' &&
      from.path !== '/login'
    ) {
      return {
        name: to.name,
        params: to.params,
        query: { ...to.query, returnTo: activityReturnPath(from.fullPath) },
        hash: to.hash,
      }
    }
    if (accountBackend && (to.meta.requiresLogin || to.name === 'home')) {
      try {
        await accountRequest('/me')
      } catch {
        return { path: '/login', query: { redirect: to.fullPath } }
      }
      return
    }
    if (activityDemoMode && to.meta.requiresLogin && !hasDemoSession()) {
      return { path: '/login', query: { redirect: to.fullPath } }
    }
  })
}
