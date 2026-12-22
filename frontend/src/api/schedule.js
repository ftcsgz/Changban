import request from './request'

export const getTodaySchedules = (userId, config) =>
  request.get(`/schedules/today/${userId}`, config)
export const createSchedule = (data, config) => request.post('/schedules', data, config)
export const completeSchedule = (id, data, config) =>
  request.put(`/schedules/${id}/complete`, data, config)

export const updateSchedule = (id, data, config) => request.put('/schedules/' + id, data, config)
export const deleteSchedule = (id, config) => request.delete('/schedules/' + id, config)
