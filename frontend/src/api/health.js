import request from './request'

// Health records and trend data
export const getHealthRecords = (userId, config) => request.get(`/health/records/${userId}`, config)
export const createHealthRecord = (data, config) => request.post('/health/records', data, config)

export const getWeeklyReport = (elderId, weekStart, signal) =>
  request.get('/health/weekly/' + elderId, {
    params: { weekStart },
    signal,
    skipErrorMessage: true,
    skipLoading: true
  })

// Daily health logs
export const getExerciseLogs = (userId, config) => request.get(`/health/exercise/${userId}`, config)
export const createExerciseLog = (data, config) => request.post('/health/exercise', data, config)

export const getSleepLogs = (userId, config) => request.get(`/health/sleep/${userId}`, config)
export const createSleepLog = (data, config) => request.post('/health/sleep', data, config)

export const getSpo2Logs = (userId, config) => request.get(`/health/spo2/${userId}`, config)
export const createSpo2Log = (data, config) => request.post('/health/spo2', data, config)

export const getWeightLogs = (userId, config) => request.get(`/health/weight/${userId}`, config)
export const createWeightLog = (data, config) => request.post('/health/weight', data, config)
