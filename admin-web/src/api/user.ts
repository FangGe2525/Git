import http from './http'

export const listUsers = (params: Record<string, unknown>) => http.get('/users', { params })

export const createUser = (data: Record<string, unknown>) => http.post('/users', data)

export const updateUser = (id: number, data: Record<string, unknown>) => http.put(`/users/${id}`, data)

export const resetUserPassword = (id: number, password?: string) =>
  http.post(`/users/${id}/reset-password`, { password })

export const setUserStatus = (id: number, status: 'ACTIVE' | 'DISABLED') =>
  http.put(`/users/${id}/status`, { status })
