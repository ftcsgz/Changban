import request from './request'

// Family members and binding
export const getMyFamily = (config) => request.get('/family/my-family', config)
export const getFamilyElders = (config) => request.get('/family/elders', config)
export const getFamilyHelp = (config) => request.get('/family/pending-help', config)
export const getFamilyElderInsight = (elderId, config) =>
  request.get(`/family/insight/elder/${elderId}`, config)

export const requestBindByFamily = (data, config) =>
  request.post('/family/bind/request-by-family', data, config)
export const requestBindByElder = (data, config) =>
  request.post('/family/bind/request-by-elder', data, config)
export const getPendingBindForElder = (config) =>
  request.get('/family/bind/pending-for-elder', config)
export const getPendingBindForFamily = (config) =>
  request.get('/family/bind/pending-for-family', config)
export const handleBindRequest = (requestId, data, config) =>
  request.post(`/family/bind/handle/${requestId}`, data, config)

// Family message board
export const getFamilyMessages = (elderId, config) =>
  request.get(`/family/messages/${elderId}`, config)
export const createFamilyMessage = (data, config) => request.post('/family/messages', data, config)

// Important dates
export const getImportantDates = (userId, config) =>
  request.get(`/important-dates/${userId}`, config)
export const createImportantDate = (data, config) => request.post('/important-dates', data, config)
export const deleteImportantDate = (id, config) => request.delete(`/important-dates/${id}`, config)
