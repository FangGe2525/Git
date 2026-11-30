import http from './http'

export const submitReview = (
  ticketId: number | string,
  data: { speedScore: number; qualityScore: number; attitudeScore: number; comment?: string }
) => http.post(`/tickets/${ticketId}/review`, data)
