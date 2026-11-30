import http from './http'

export interface SystemSettings {
  dispatchAutoEnabled: boolean
  aiEnabled: boolean
  aiConfigured: boolean
  aiModel: string
  qrBaseUrl: string
}

export const getSystemSettings = () => http.get('/settings/system')

export const updateSystemSettings = (data: Partial<Pick<SystemSettings, 'dispatchAutoEnabled' | 'aiEnabled'>>) =>
  http.put('/settings/system', data)
