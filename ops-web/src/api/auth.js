import http from './http'

export const login = (username, password) => http.post('/api/auth/login', { username, password })
export const me = () => http.get('/api/auth/me')
export const stepUp = (password) => http.post('/api/auth/step-up', { password })
export const ssoStatus = () => http.get('/api/auth/sso/status')
