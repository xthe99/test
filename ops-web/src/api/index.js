import http from './http'

export const login = (username, password) => http.post('/api/auth/login', { username, password })
export const me = () => http.get('/api/auth/me')
export const stepUp = (password) => http.post('/api/auth/step-up', { password })

export const getOverview = () => http.get('/api/overview')
export const listServices = () => http.get('/api/services')
export const getService = (id) => http.get(`/api/services/${id}`)
export const createService = (body) => http.post('/api/services', body)
export const updateService = (id, body) => http.put(`/api/services/${id}`, body)
export const listBindings = (id) => http.get(`/api/services/${id}/bindings`)
export const upsertBinding = (id, body) => http.post(`/api/services/${id}/bindings`, body)
export const discoverCandidates = (env = 'DEV') => http.get('/api/services/discover/candidates', { params: { env } })
export const importCandidate = (body) => http.post('/api/services/discover/import', body)

export const listTickets = (serviceId) => http.get('/api/tickets', { params: serviceId ? { serviceId } : {} })
export const getTicket = (id) => http.get(`/api/tickets/${id}`)
export const createTicket = (body) => http.post('/api/tickets', body)
export const ticketAction = (id, action, body) => http.post(`/api/tickets/${id}/${action}`, body || {})

export const getConfig = (serviceId, env) => http.get('/api/nacos/configs', { params: { serviceId, env } })
export const diffConfig = (serviceId, leftEnv, rightEnv) =>
  http.get('/api/nacos/configs/diff', { params: { serviceId, leftEnv, rightEnv } })
export const getInstances = (serviceId, env) => http.get('/api/nacos/instances', { params: { serviceId, env } })
export const listSnapshots = (serviceId, env) => http.get('/api/config-snapshots', { params: { serviceId, env } })

export const listAlerts = (serviceKey) => http.get('/api/alerts', { params: serviceKey ? { serviceKey } : {} })
export const claimAlert = (id) => http.post(`/api/alerts/${id}/claim`)
export const closeAlert = (id, note) => http.post(`/api/alerts/${id}/close`, { note })

export const listAudits = (params) => http.get('/api/audits', { params })
export const getPolicy = () => http.get('/api/policy')
export const listOncall = () => http.get('/api/oncall')
export const upsertOncall = (body) => http.post('/api/oncall', body)
export const listGrants = () => http.get('/api/rbac/grants')
export const createGrant = (body) => http.post('/api/rbac/grants', body)
export const getObsLinks = (serviceId, env) => http.get(`/api/observability/${serviceId}/links`, { params: { env } })
