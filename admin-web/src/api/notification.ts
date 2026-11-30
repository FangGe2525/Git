import http from './http'

export const listNotifications = (params: Record<string, unknown>) =>
  http.get('/notifications', { params })

export const getUnreadCount = () => http.get('/notifications/unread-count')

export const markNotificationRead = (id: number) => http.post(`/notifications/${id}/read`)

export const markAllNotificationsRead = () => http.post('/notifications/read-all')
