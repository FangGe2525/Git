import http from './http'

export interface RegisterPayload {
  phone: string
  password: string
  realName: string
  building: string
  unit?: string
  room: string
}

export const registerOwner = (data: RegisterPayload) => http.post('/auth/register', data)

export const changePassword = (oldPassword: string, newPassword: string) =>
  http.post('/auth/change-password', { oldPassword, newPassword })
