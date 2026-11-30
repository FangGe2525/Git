import http from './http'

export const listReviews = (params: Record<string, unknown>) => http.get('/reviews', { params })

export const reviewStats = () => http.get('/reviews/stats')

export const followUpReview = (id: number, content: string) =>
  http.post(`/reviews/${id}/follow-up`, { content })
