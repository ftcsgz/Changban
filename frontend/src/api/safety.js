import request from './request'

export const getCurrentWeather = (config) => request.get('/public/weather', config)

// Daily safety check-in
export const getTodayCheckinStatus = (config) => request.get('/safe/today-status', config)
export const createCheckin = (data, config) => request.post('/safe/checkin', data, config)

// Contacts belong to the authenticated elder; never send a client-selected owner.
export const getEmergencyContacts = (config) => request.get('/emergency-contacts', config)
export const createEmergencyContact = (data, config) =>
  request.post('/emergency-contacts', data, config)
export const deleteEmergencyContact = (id, config) =>
  request.delete(`/emergency-contacts/${id}`, config)

// Emergency help requests
export const createHelpLog = (data, config) => request.post('/help/log', data, config)
export const getHelpLogs = (userId, config) => request.get(`/help/logs/${userId}`, config)
export const updateHelpLogStatus = (id, data, config) =>
  request.put(`/help/log/${id}/status`, data, config)
export const updateHelpProgress = (id, action, revision, config) =>
  request.put(`/help/log/${id}/${action}`, null, { ...config, params: { revision } })

export const updateEmergencyContact = (id, data, config) =>
  request.put('/emergency-contacts/' + id, data, config)
