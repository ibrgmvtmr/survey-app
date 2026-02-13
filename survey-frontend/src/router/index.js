import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '@/stores/auth'

const routes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/auth/LoginView.vue'),
    meta: { guest: true }
  },
  {
    path: '/register',
    name: 'Register',
    component: () => import('@/views/auth/RegisterView.vue'),
    meta: { guest: true }
  },
  {
    path: '/',
    component: () => import('@/layouts/DefaultLayout.vue'),
    meta: { requiresAuth: true },
    children: [
      {
        path: '',
        redirect: '/surveys'
      },
      {
        path: 'surveys',
        name: 'Surveys',
        component: () => import('@/views/user/SurveyListView.vue')
      },
      {
        path: 'surveys/:id',
        name: 'TakeSurvey',
        component: () => import('@/views/user/SurveyTakeView.vue')
      },
      {
        path: 'my-submissions',
        name: 'MySubmissions',
        component: () => import('@/views/user/MySubmissionsView.vue')
      }
    ]
  },
  {
    path: '/admin',
    component: () => import('@/layouts/AdminLayout.vue'),
    meta: { requiresAuth: true, requiresAdmin: true },
    children: [
      {
        path: '',
        name: 'AdminDashboard',
        component: () => import('@/views/admin/AdminDashboard.vue')
      },
      {
        path: 'surveys',
        name: 'AdminSurveys',
        component: () => import('@/views/admin/AdminSurveyList.vue')
      },
      {
        path: 'surveys/:id/edit',
        name: 'SurveyEditor',
        component: () => import('@/views/admin/SurveyEditorView.vue')
      },
      {
        path: 'surveys/:id/results',
        name: 'SurveyResults',
        component: () => import('@/views/admin/SurveyResultsView.vue')
      }
    ]
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach((to, from, next) => {
  const auth = useAuthStore()

  if (to.meta.requiresAuth && !auth.isLoggedIn) {
    return next({ name: 'Login', query: { redirect: to.fullPath } })
  }
  if (to.meta.requiresAdmin && !auth.isAdmin) {
    return next({ name: 'Surveys' })
  }
  if (to.meta.guest && auth.isLoggedIn) {
    return next({ name: 'Surveys' })
  }
  next()
})

export default router
