import http from './http'

export const listTickets = (serviceId) => http.get('/api/tickets', { params: serviceId ? { serviceId } : {} })
export const getTicket = (id) => http.get(`/api/tickets/${id}`)
export const createTicket = (body) => http.post('/api/tickets', body)
export const ticketAction = (id, action, body) => http.post(`/api/tickets/${id}/${action}`, body || {})
export const scoreTicket = (id) => http.get(`/api/risk/tickets/${id}`)
