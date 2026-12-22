import request from './request'

const options = { skipErrorMessage: true }
const post = (path, data) => request.post(path, data, options)
const recovery = '/auth/recovery'
const security = '/user/security'

// Public pages must not attach an existing session or any cookies to this capability check.
export async function recoveryOptions(signal) {
  const base = (import.meta.env.VITE_API_BASE_URL || '/api').replace(/\/+$/, '')
  const response = await fetch(base + '/public/recovery-options', {
    method: 'GET',
    credentials: 'omit',
    redirect: 'error',
    cache: 'no-store',
    signal
  })
  if (!response.ok) throw new Error('暂时无法读取找回方式')
  const options = await response.json()
  if (typeof options?.mailAvailable !== 'boolean') throw new Error('找回方式信息不完整')
  return options.mailAvailable
}

export const securitySettings = (config = {}) => request.get(security, { ...options, ...config })
export const createBackup = (password) => post(security + '/backup', { password })
export const bindEmail = (data) => post(security + '/email', data)
export const requestCode = (mode, email, password) => {
  if (mode === 'bind') return post(security + '/code', { email, password })
  return post(recovery + (mode === 'register' ? '/register-code' : '/code'), { email })
}
export const verify = (data) => post(recovery + '/verify', data)
export const resetPassword = (ticket, newPassword) =>
  post(recovery + '/reset', { ticket, newPassword })
