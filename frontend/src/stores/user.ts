import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import type { User, LoginRequest, RegisterRequest, UpdateUserRequest } from '@/types/api'
import { login as loginApi, register as registerApi } from '@/api/auth'
import request from '@/api/request'
import { ElMessage } from 'element-plus'

export const useUserStore = defineStore('user', () => {
  const token = ref<string>(localStorage.getItem('accessToken') || '')
  const refreshToken = ref<string>(localStorage.getItem('refreshToken') || '')
  const userInfo = ref<User | null>(null)

  const isLoggedIn = computed(() => !!token.value)
  const isAdmin = computed(() => userInfo.value?.role === 'ADMIN')
  const username = computed(() => userInfo.value?.username || userInfo.value?.nickname || '')
  const avatar = computed(() => userInfo.value?.avatar || '')

  /** 登录 */
  async function login(data: LoginRequest) {
    const res = await loginApi(data)
    const data_ = res.data
    token.value = data_.accessToken
    refreshToken.value = data_.refreshToken
    localStorage.setItem('accessToken', data_.accessToken)
    localStorage.setItem('refreshToken', data_.refreshToken)
    // 登录后获取用户信息
    await fetchUserInfo()
    return data_
  }

  /** 注册 */
  async function register(data: RegisterRequest) {
    await registerApi(data)
  }

  /** 获取用户信息 */
  async function fetchUserInfo() {
    const res: any = await request.get('/api/user/info')
    userInfo.value = res.data
    localStorage.setItem('userInfo', JSON.stringify(res.data))
  }

  /** 更新用户信息 */
  async function updateUserInfo(data: UpdateUserRequest) {
    await request.put('/api/user/info', data)
    await fetchUserInfo()
  }

  /** 退出登录 */
  function logout() {
    token.value = ''
    refreshToken.value = ''
    userInfo.value = null
    localStorage.removeItem('accessToken')
    localStorage.removeItem('refreshToken')
    localStorage.removeItem('userInfo')
  }

  /** 从 localStorage 恢复登录态 */
  function restoreSession() {
    const storedToken = localStorage.getItem('accessToken')
    const storedUser = localStorage.getItem('userInfo')
    if (storedToken) {
      token.value = storedToken
    }
    if (storedUser) {
      try {
        userInfo.value = JSON.parse(storedUser)
      } catch {
        // ignore
      }
    }
  }

  return {
    token,
    refreshToken,
    userInfo,
    isLoggedIn,
    isAdmin,
    username,
    avatar,
    login,
    register,
    fetchUserInfo,
    updateUserInfo,
    logout,
    restoreSession,
  }
})
