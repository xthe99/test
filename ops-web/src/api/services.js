import http from './http'

export const listServices = () => http.get('/api/services')
export const getService = (id) => http.get(`/api/services/${id}`)
export const createService = (body) => http.post('/api/services', body)
export const updateService = (id, body) => http.put(`/api/services/${id}`, body)
export const listBindings = (id) => http.get(`/api/services/${id}/bindings`)
export const upsertBinding = (id, body) => http.post(`/api/services/${id}/bindings`, body)
export const discoverCandidates = (env = 'DEV') => http.get('/api/services/discover/candidates', { params: { env } })
export const importCandidate = (body) => http.post('/api/services/discover/import', body)

export const getConfig = (serviceId, env) => http.get('/api/nacos/configs', { params: { serviceId, env } })
export const diffConfig = (serviceId, leftEnv, rightEnv) =>
  http.get('/api/nacos/configs/diff', { params: { serviceId, leftEnv, rightEnv } })
export const getInstances = (serviceId, env) => http.get('/api/nacos/instances', { params: { serviceId, env } })
export const listSnapshots = (serviceId, env) => http.get('/api/config-snapshots', { params: { serviceId, env } })
export const getObsLinks = (serviceId, env) => http.get(`/api/observability/${serviceId}/links`, { params: { env } })
