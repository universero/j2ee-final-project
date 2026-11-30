import { createRouter, createWebHistory } from 'vue-router'
import { installRouteGuards } from './guards'

// Layouts
import LandingLayout from '@/layouts/LandingLayout.vue'
import AuthLayout from '@/layouts/AuthLayout.vue'
import AppLayout from '@/layouts/AppLayout.vue'

// Pages
import LandingPage from '@/views/landing/LandingPage.vue'
import LoginPage from '@/views/auth/LoginPage.vue'
import ExplorePage from '@/views/events/ExplorePage.vue'
import ActivityDetailPage from '@/views/events/ActivityDetailPage.vue'
import HomePage from '@/views/user/HomePage.vue'
import MyActivitiesPage from '@/views/user/MyActivitiesPage.vue'
import ActivityEditorPage from '@/views/events/ActivityEditorPage.vue'

const routes = [
  // 公共页面
  {
    path: '/',
    component: LandingLayout,
    children: [
      {
        path: '',
        name: 'landing',
        component: LandingPage,
      },
    ],
  },

  // 认证页面
  {
    path: '/login',
    component: AuthLayout,
    children: [
      {
        path: '',
        name: 'login',
        component: LoginPage,
      },
    ],
  },

  // 应用主体页面
  {
    path: '/',
    component: AppLayout,
    children: [
      {
        path: 'me/activities',
        name: 'my-activities',
        meta: { requiresLogin: true },
        component: MyActivitiesPage,
      },
      {
        path: 'create',
        name: 'create-activity',
        meta: { requiresLogin: true },
        component: ActivityEditorPage,
      },
      {
        path: 'activities/:id/edit',
        name: 'edit-activity',
        meta: { requiresLogin: true },
        component: ActivityEditorPage,
      },
      {
        path: 'activities/:id',
        name: 'activity-detail',
        component: ActivityDetailPage,
      },
      {
        path: 'explore',
        name: 'explore',
        component: ExplorePage,
      },
      {
        path: 'activities/:activityId',
        name: 'activity-detail',
        component: ActivityDetailPage,
        props: true,
      },
      {
        path: 'home',
        name: 'home',
        component: HomePage,
      },
    ],
  },
]

const router = createRouter({
  // 使用 HTML5 History 模式
  history: createWebHistory(),
  // 路由配置
  routes,
  // 页面滚动行为
  scrollBehavior(to, from, savedPosition) {
    if (savedPosition) {
      return savedPosition
    }

    return { top: 0 }
  },
})
installRouteGuards(router)
export default router
