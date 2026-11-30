import { createRouter, createWebHistory } from 'vue-router'
import { storage, TOKEN_KEY } from '../utils/storage'

const router = createRouter({
  history: createWebHistory('/m/'),
  routes: [
    { path: '/', redirect: '/tickets' },
    {
      path: '/login',
      name: 'login',
      component: () => import('../views/Login.vue'),
      meta: { public: true }
    },
    {
      path: '/register',
      name: 'register',
      component: () => import('../views/Register.vue'),
      meta: { public: true }
    },
    { path: '/report', name: 'report', component: () => import('../views/Report.vue') },
    { path: '/tickets', name: 'tickets', component: () => import('../views/MyTickets.vue') },
    { path: '/tickets/:id', name: 'ticket-detail', component: () => import('../views/TicketDetail.vue') },
    {
      path: '/notifications',
      name: 'notifications',
      component: () => import('../views/Notifications.vue')
    }
  ]
})

router.beforeEach((to) => {
  const token = storage.get(TOKEN_KEY)
  if (!to.meta.public && !token) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  if ((to.path === '/login' || to.path === '/register') && token) {
    return '/tickets'
  }
  return true
})

export default router
