import axios from 'axios'
import { message } from '@/utils/feedback'
import { beginLoading, endLoading } from '@/utils/loadingService'
import { clearSession } from '@/utils/storagePrefs'

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || '/api'

/**
 * Axios 实例。请求可带配置：
 * - skipLoading: 不计入全屏加载（如心跳、轮询）
 * - skipErrorMessage: 不弹全局提示（如登录页自定义文案、静默请求）
 */
const request = axios.create({
  baseURL: API_BASE_URL,
  timeout: 15000,
  headers: {
    'Content-Type': 'application/json'
  }
})

request.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('authToken')
    if (token && !isAuthEndpoint(config.url || '')) {
      config.headers.Authorization = `Bearer ${token}`
    }

    if (!config.skipLoading) {
      beginLoading()
    }

    return config
  },
  (error) => {
    return Promise.reject(error)
  }
)

request.interceptors.response.use(
  (response) => {
    endLoading(response.config)

    return response.data
  },
  (error) => {
    const cfg = error.config || {}
    endLoading(cfg)

    let errorMessage = '暂时无法完成操作，请稍后重试。'
    const url = cfg.url || ''
    const skipMsg = !!cfg.skipErrorMessage

    // Only retry reads. Never replay a user's message, check-in or confirmation.
    if (
      cfg.method === 'get' &&
      /^\/(family\/|health\/reminders\/|safe\/today-status|help\/logs\/)/.test(url) &&
      (['ERR_NETWORK', 'ECONNABORTED'].includes(error.code) || error.response?.status >= 500) &&
      cfg.headers?.Authorization === 'Bearer ' + localStorage.getItem('authToken')
    ) {
      window.dispatchEvent(new Event('changban:sync-missed'))
    }

    if (error.code === 'ERR_NETWORK' || error.message?.includes('Network Error')) {
      errorMessage = '暂时连不上常伴，请检查网络后重试。'

      if (!skipMsg) {
        message.error(errorMessage)
      }
      return Promise.reject(enrichError(errorMessage, error))
    }
    if (error.code === 'ECONNABORTED') {
      errorMessage = '等待时间过长，请检查网络，稍后再试。'

      if (!skipMsg) {
        message.error(errorMessage)
      }
      return Promise.reject(enrichError(errorMessage, error))
    }
    if (error.response?.status === 401) {
      if (isAuthEndpoint(url)) {
        errorMessage = pickServerMessage(error.response?.data) || '用户名或密码错误'
        if (!skipMsg) {
          message.error(errorMessage)
        }
        return Promise.reject(enrichError(errorMessage, error))
      }

      errorMessage = '登录已过期，请重新登录'

      if (cfg.headers?.Authorization !== 'Bearer ' + localStorage.getItem('authToken'))
        return Promise.reject(error)
      clearSession()
      if (!skipMsg) {
        message.warning(errorMessage)
      }
      import('@/router').then((m) => {
        const r = m.default
        const cur = r.currentRoute.value
        if (cur.meta?.requiresAuth && cur.path !== '/login') {
          r.push({ path: '/login', query: { redirect: cur.fullPath, expired: '1' } }).catch(
            () => {}
          )
        }
      })
      return Promise.reject(enrichError(errorMessage, error))
    } else if (error.response?.status === 403) {
      errorMessage = pickServerMessage(error.response?.data) || '当前账号无法进行这项操作。'

      if (!skipMsg) {
        message.error(errorMessage)
      }
    } else if (error.response?.status === 400) {
      errorMessage = pickServerMessage(error.response?.data) || '请检查填写的内容后重试。'

      if (!skipMsg) {
        message.warning(errorMessage)
      }
    } else if (error.response?.status === 404) {
      errorMessage = pickServerMessage(error.response?.data) || '找不到这条记录，请刷新页面查看。'

      if (!skipMsg) message.warning(errorMessage)
      return Promise.reject(enrichError(errorMessage, error))
    } else if (error.response?.status >= 500) {
      errorMessage = pickServerMessage(error.response?.data) || '常伴暂时无法使用，请稍后重试。'

      if (!skipMsg) {
        message.error(errorMessage)
      }
    } else {
      errorMessage = pickServerMessage(error.response?.data) || errorMessage

      if (!skipMsg) {
        message.error(errorMessage)
      }
    }

    return Promise.reject(enrichError(errorMessage, error))
  }
)

function enrichError(messageText, axiosError) {
  const e = new Error(messageText)
  if (axiosError) {
    if (axiosError.code) e.code = axiosError.code
    if (axiosError.response) e.response = axiosError.response
  }
  return e
}

function isAuthEndpoint(url) {
  if (!url) return false
  return url.includes('/auth/login') || url.includes('/auth/register')
}

/** 保留业务提示，避免把代理错误页或默认 HTTP 状态描述交给用户。 */
function pickServerMessage(data) {
  const text = typeof data === 'string' ? data : data?.message || data?.error
  if (typeof text !== 'string' || !/\p{Script=Han}/u.test(text) || /^\s*</.test(text)) return null
  return text
}

export default request
