import { createRouter, createWebHistory } from 'vue-router'
import { storage, TOKEN_KEY } from '../utils/storage'

const router = createRouter({
  history: createWebHistory('/admin/'),
  routes: [
    { path: '/', redirect: '/tickets' },
    {
      path: '/login',
      name: 'login',
      component: () => import('../views/Login.vue'),
      meta: { public: true }
    },
    {
      path: '/',
      component: () => import('../layouts/AdminLayout.vue'),
      children: [
        { path: 'tickets', name: 'tickets', component: () => import('../views/TicketList.vue') },
        { path: 'reviews', name: 'reviews', component: () => import('../views/Reviews.vue') }
      ]
    }
  ]
})

router.beforeEach((to) => {
  const token = storage.get(TOKEN_KEY)
  if (!to.meta.public && !token) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  if (to.path === '/login' && token) {
    return '/tickets'
  }
  return true
})

export default router
