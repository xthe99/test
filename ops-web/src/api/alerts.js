import http from './http'

export const listAlerts = (serviceKey) => http.get('/api/alerts', { params: serviceKey ? { serviceKey } : {} })
export const claimAlert = (id) => http.post(`/api/alerts/${id}/claim`)
export const closeAlert = (id, note) => http.post(`/api/alerts/${id}/close`, { note })
export const listSilences = () => http.get('/api/alerts/silences')
export const createSilence = (body) => http.post('/api/alerts/silences', body)
export const expireSilence = (id) => http.post(`/api/alerts/silences/${id}/expire`)
export const createPostmortem = (id, body) => http.post(`/api/alerts/${id}/postmortem`, body)
export const alertRulesLink = (serviceKey) => http.get('/api/alerts/rules/link', { params: { serviceKey } })
