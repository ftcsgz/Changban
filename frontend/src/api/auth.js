import request from './request'

/** 登录/注册错误由页面自行提示，避免与全局拦截重复 */
export const login = (data) => {
  return request.post('/auth/login', data, { skipErrorMessage: true })
}

export const register = (data) => {
  return request.post('/auth/register', data, { skipErrorMessage: true })
}
