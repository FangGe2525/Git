import http from './http'

export interface QrPoint {
  code: string
  label?: string
}

export const downloadQrZip = (points: QrPoint[]) =>
  http.post('/settings/qrcodes', { points }, { responseType: 'blob' })

export const previewQr = (point: QrPoint) => http.post('/settings/qrcodes/preview', point)
