import http from './http'

export const getOverview = () => http.get('/api/overview')
export const listAudits = (params) => http.get('/api/audits', { params })
export const getPolicy = () => http.get('/api/policy')
export const listOncall = () => http.get('/api/oncall')
export const upsertOncall = (body) => http.post('/api/oncall', body)
export const listGrants = () => http.get('/api/rbac/grants')
export const createGrant = (body) => http.post('/api/rbac/grants', body)
