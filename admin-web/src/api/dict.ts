import http from './http'

export type DictType = 'BUILDING' | 'UNIT' | 'CATEGORY' | 'PROBLEM_TYPE'

/** 前台只读：启用的字典项 */
export const getDict = (type: DictType) => http.get(`/dict/${type}`)

/** 管理端：含停用项 */
export const getAdminDict = (type: DictType) => http.get(`/settings/dict/${type}`)

export const createDictItem = (data: { type: DictType; value: string; sortNo?: number }) =>
  http.post('/settings/dict', data)

export const updateDictItem = (
  id: number,
  data: { value: string; sortNo?: number; enabled?: boolean }
) => http.put(`/settings/dict/${id}`, data)
