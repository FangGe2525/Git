import http from './http'

export type DictType = 'BUILDING' | 'UNIT' | 'CATEGORY' | 'PROBLEM_TYPE'

export const getDict = (type: DictType) => http.get(`/dict/${type}`)
