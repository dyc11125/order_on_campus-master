import axios from 'axios'

const request = axios.create({
  baseURL: '/api/v1',
  timeout: 10000,
})

let errorToast = null
let successToast = null
/** @param {(text: string) => void} fn */
function setHandler (name, fn) {
  if (name === 'error') errorToast = fn
  else successToast = fn
}
export function registerMsgHandlers ({ onError, onSuccess }) {
  setHandler('error', onError)
  setHandler('success', onSuccess)
}

// Request interceptor: attach token
request.interceptors.request.use(config => {
  const token = localStorage.getItem('token')
  if (token && token !== 'undefined' && token !== 'null') {
    config.headers.Authorization = token
  }
  return config
})

// Response interceptor: unwrap data, handle auth errors, auto-toast
request.interceptors.response.use(
  res => {
    if (res.data.code === 401) {
      // 只有之前有 token 才视为登录过期跳转；游客直接拒绝即可
      const hadToken = localStorage.getItem('token')
      if (hadToken && hadToken !== 'undefined' && hadToken !== 'null') {
        localStorage.removeItem('token')
        localStorage.removeItem('role')
        localStorage.removeItem('profile')
        window.location.href = '/login'
      }
      return Promise.reject(new Error(res.data.msg || '请先登录'))
    }
    // 403 是业务权限不足（如食安投诉仅平台可判定），不是登录过期：
    // 不登出，继续走下面的统一提示，调用方可以拿到 code=403 的响应。
    // Attach backend msg as meta for convenience
    if (res.data.msg) {
      res.data._msg = res.data.msg
    }
    // Auto-show backend message: 200/201 为成功，其他为业务错误
    const isSuccess = res.data.code === 200 || res.data.code === 201
    if (res.data.msg && isSuccess && successToast) {
      if (res.data.msg !== 'ok') {
        successToast(res.data.msg)
      }
    } else if (res.data.msg && !isSuccess && errorToast) {
      errorToast(res.data.msg)
    }
    return res.data
  },
  err => {
    if (err.response?.status === 401) {
      // 只有之前有 token 才视为登录过期跳转
      const hadToken = localStorage.getItem('token')
      if (hadToken && hadToken !== 'undefined' && hadToken !== 'null') {
        localStorage.removeItem('token')
        localStorage.removeItem('role')
        localStorage.removeItem('profile')
        window.location.href = '/login'
      }
    }
    const backendMsg = err.response?.data?.msg || '网络错误'
    if (errorToast) {
      errorToast(backendMsg)
    }
    return Promise.reject(new Error(backendMsg))
  }
)

export default request
