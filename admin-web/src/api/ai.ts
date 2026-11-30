import http from './http'

export const aiClassifyTicket = (id: number) => http.post(`/tickets/${id}/ai-classify`)

export const autoAssignTicket = (id: number) => http.post(`/tickets/${id}/auto-assign`)
