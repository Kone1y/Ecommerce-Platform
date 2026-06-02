import axios from 'axios'
import type { Result } from '@/types/api'
import { ElMessage } from 'element-plus'

const request = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL,
  timeout: 10000,
})

// 请求拦截器：自动附加 access token
request.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('accessToken')
    if (token) {
      config.headers.Authorization = `Bearer ${token}`
    }
    return config
  },
  (error) => Promise.reject(error)
)

// 响应拦截器：统一错误处理 + 401 token 刷新
let isRefreshing = false
let pendingRequests: Array<(token: string) => void> = []

request.interceptors.response.use(
  (response) => {
    const res = response.data as Result
    if (res.code !== 200) {
      ElMessage.error(res.message || '请求失败')
      // 401 且有 refresh token，尝试刷新
      if (res.code === 401 || response.status === 401) {
        return handleTokenRefresh(response.config)
      }
      return Promise.reject(new Error(res.message))
    }
    return response.data
  },
  (error) => {
    if (error.response?.status === 401) {
      return handleTokenRefresh(error.config)
    }
    ElMessage.error(error.response?.data?.message || error.message || '网络错误')
    return Promise.reject(error)
  }
)

function handleTokenRefresh(config: any) {
  const refreshToken = localStorage.getItem('refreshToken')
  if (!refreshToken) {
    clearAuthAndRedirect()
    return Promise.reject(new Error('登录已过期'))
  }

  if (isRefreshing) {
    return new Promise((resolve) => {
      pendingRequests.push((token: string) => {
        config.headers.Authorization = `Bearer ${token}`
        resolve(request(config))
      })
    })
  }

  isRefreshing = true
  return axios
    .post(`${import.meta.env.VITE_API_BASE_URL}/api/auth/refresh`, {
      refreshToken,
    })
    .then((res: any) => {
      const data = res.data?.data || res.data
      localStorage.setItem('accessToken', data.accessToken)
      localStorage.setItem('refreshToken', data.refreshToken)
      config.headers.Authorization = `Bearer ${data.accessToken}`
      pendingRequests.forEach((cb) => cb(data.accessToken))
      pendingRequests = []
      return request(config)
    })
    .catch(() => {
      clearAuthAndRedirect()
      return Promise.reject(new Error('登录已过期'))
    })
    .finally(() => {
      isRefreshing = false
    })
}

function clearAuthAndRedirect() {
  localStorage.removeItem('accessToken')
  localStorage.removeItem('refreshToken')
  localStorage.removeItem('userInfo')
  window.location.href = '/login'
}

export default request
