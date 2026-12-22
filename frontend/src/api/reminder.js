import request from './request'

export const getReminders = (userId, config) => request.get(`/health/reminders/${userId}`, config)
export const createReminder = (data, config) => request.post('/health/reminders', data, config)
export const deleteReminder = (id, config) => request.delete(`/health/reminders/${id}`, config)
export const markReminderTaken = (id, data, config) =>
  request.post(`/health/reminders/${id}/taken`, data, config)
