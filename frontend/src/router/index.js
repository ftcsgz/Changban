import { createRouter, createWebHistory } from 'vue-router'
import { message } from '@/utils/feedback'
import { clearSession } from '@/utils/storagePrefs'
import NProgress from 'nprogress'
import 'nprogress/nprogress.css'

NProgress.configure({ showSpinner: false, trickleSpeed: 200 })

function getRoleHomePath(role) {
  if (role === 'ROLE_ELDER') return '/elder/home'
  if (role === 'ROLE_FAMILY') return '/family/home'
  return null
}

function clearUnsupportedSession() {
  clearSession()
}

const sharedPages = [
  {
    path: 'inbox',
    component: () => import('@/views/notification/InboxView.vue'),
    meta: { title: '消息中心' }
  },
  {
    path: 'security',
    component: () => import('@/views/auth/SecurityCenter.vue'),
    meta: { title: '账号安全' }
  }
]

const routes = [
  {
    path: '/',
    component: () => import('@/layouts/PublicSiteLayout.vue'),
    children: [
      {
        path: '',
        name: 'Home',
        component: () => import('@/views/public/HomeView.vue'),
        meta: { title: '首页' }
      },
      {
        path: 'about',
        name: 'About',
        component: () => import('@/views/public/AboutView.vue'),
        meta: { title: '功能介绍' }
      },
      {
        path: 'help',
        name: 'Help',
        component: () => import('@/views/public/HelpView.vue'),
        meta: { title: '帮助中心' }
      },
      {
        path: 'contact',
        name: 'Contact',
        component: () => import('@/views/public/ContactView.vue'),
        meta: { title: '使用说明' }
      },
      {
        path: 'privacy',
        name: 'PrivacyPolicy',
        component: () => import('@/views/public/PrivacyPolicy.vue'),
        meta: { title: '隐私说明' }
      },
      {
        path: 'terms',
        name: 'TermsOfService',
        component: () => import('@/views/public/TermsOfService.vue'),
        meta: { title: '服务条款' }
      },
      {
        path: 'login',
        name: 'Login',
        component: () => import('@/views/auth/Login.vue'),
        meta: { title: '登录' }
      },
      {
        path: 'recovery',
        name: 'Recovery',
        component: () => import('@/views/auth/Recovery.vue'),
        meta: { title: '找回账号或密码' }
      },
      {
        path: 'register',
        name: 'Register',
        component: () => import('@/views/auth/Register.vue'),
        meta: { title: '注册' }
      },
      {
        path: ':pathMatch(.*)*',
        name: 'NotFound',
        component: () => import('@/views/public/NotFound.vue'),
        meta: { title: '页面未找到' }
      }
    ]
  },
  {
    path: '/elder',
    component: () => import('@/layouts/ElderAppLayout.vue'),
    redirect: '/elder/home',
    meta: { requiresAuth: true, role: 'ROLE_ELDER', title: '长辈端' },
    children: [
      ...sharedPages,
      {
        path: 'home',
        name: 'ElderHome',
        component: () => import('@/views/elder/ElderHome.vue'),
        meta: { title: '首页' }
      },
      {
        path: 'health',
        name: 'ElderHealth',
        component: () => import('@/views/elder/ElderHealth.vue'),
        meta: { title: '健康记录' }
      },
      {
        path: 'service',
        name: 'ElderService',
        component: () => import('@/views/elder/ElderService.vue'),
        meta: { title: '日常安排' }
      },
      {
        path: 'profile',
        name: 'ElderProfile',
        component: () => import('@/views/elder/ElderProfile.vue'),
        meta: { title: '个人中心' }
      }
    ]
  },
  {
    path: '/family',
    component: () => import('@/layouts/FamilyAppLayout.vue'),
    redirect: '/family/home',
    meta: { requiresAuth: true, role: 'ROLE_FAMILY', title: '子女端' },
    children: [
      ...sharedPages,
      {
        path: 'home',
        name: 'FamilyHome',
        component: () => import('@/views/family/FamilyHome.vue'),
        meta: { title: '家庭首页' }
      },
      {
        path: 'health',
        name: 'FamilyHealth',
        component: () => import('@/views/family/FamilyHealth.vue'),
        meta: { title: '父母健康' }
      },
      {
        path: 'care',
        name: 'FamilyCare',
        component: () => import('@/views/family/FamilyCare.vue'),
        meta: { title: '家庭关怀' }
      },
      {
        path: 'profile',
        name: 'FamilyProfile',
        component: () => import('@/views/family/FamilyProfile.vue'),
        meta: { title: '个人中心' }
      }
    ]
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior(to) {
    if (to.path.endsWith('/profile') && ['#family', '#incoming', '#outgoing'].includes(to.hash))
      return false
    if (to.path === '/elder/service' && ['#contacts', '#progress'].includes(to.hash)) return false
    if (to.path === '/elder/service' || to.path === '/family/care') return { top: 0 }
    if (to.hash && /^#[a-z][a-z0-9-]*$/i.test(to.hash)) {
      return new Promise((resolve) =>
        requestAnimationFrame(() => resolve({ el: to.hash, top: 96 }))
      )
    }
    return { top: 0 }
  }
})

router.afterEach((to) => {
  NProgress.done()
  const base = '常伴'
  const fromMatch = [...to.matched].reverse().find((r) => r.meta?.title)
  const extra = fromMatch?.meta?.title ? ` — ${fromMatch.meta.title}` : ''
  document.title = `${base}${extra}`
})

router.onError((err) => {
  NProgress.done()
  console.error('[Router]', err)
  message.error('页面加载失败，请刷新后重试')
})

router.beforeEach((to, from, next) => {
  if (to.path !== from.path || to.name !== from.name) {
    NProgress.start()
  }
  const token = localStorage.getItem('authToken')
  const role = localStorage.getItem('userRole')
  const roleHomePath = getRoleHomePath(role)

  if (token && !roleHomePath) {
    clearUnsupportedSession()
    if (to.path === '/login') {
      next()
    } else {
      next('/login')
    }
    return
  }

  if (to.name === 'NotFound') {
    next()
    return
  }

  if (to.meta.requiresAuth) {
    if (!token) {
      next({ path: '/login', query: { redirect: to.fullPath } })
    } else if (to.meta.role && role !== to.meta.role) {
      next(roleHomePath)
    } else {
      next()
    }
  } else if (token && (to.path === '/login' || to.path === '/register')) {
    next(roleHomePath)
  } else {
    next()
  }
})

export default router
