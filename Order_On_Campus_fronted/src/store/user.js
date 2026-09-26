import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { authApi } from '@/api/auth'

export const useUserStore = defineStore('user', () => {
  function safeJsonParse(key, fallback) {
    try { return JSON.parse(localStorage.getItem(key) || fallback) } catch { return JSON.parse(fallback) }
  }

  const token = ref(['undefined', 'null'].includes(localStorage.getItem('token')) ? '' : (localStorage.getItem('token') || ''))
  const role = ref(['undefined', 'null'].includes(localStorage.getItem('role')) ? '' : (localStorage.getItem('role') || ''))
  const profile = ref(safeJsonParse('profile', 'null'))
  const managedWindowId = ref(safeJsonParse('managedWindowId', 'null'))
  const managedWindowName = ref(localStorage.getItem('managedWindowName') || '')
  const managedCanteenId = ref(safeJsonParse('managedCanteenId', 'null'))
  const managedCanteenName = ref(localStorage.getItem('managedCanteenName') || '')
  const managedWindows = ref(safeJsonParse('managedWindows', '[]'))

  const isLoggedIn = computed(() => !!token.value)
  const isStudent = computed(() => role.value === 'student')
  const isCanteenAdmin = computed(() => role.value === 'canteen_admin')
  const isSystemAdmin = computed(() => role.value === 'system_admin')

  function setAuth(t, r, p) {
    if (!t || t === 'undefined' || t === 'null') {
      console.warn('[user store] setAuth called with invalid token, skipping')
      return
    }
    token.value = t
    role.value = r || ''
    profile.value = p || null
    localStorage.setItem('token', t)
    localStorage.setItem('role', r || '')
    // 清理可能存在的 "undefined"/"null" 脏字符串
    if (p === undefined || p === null || p === 'undefined' || p === 'null') {
      localStorage.removeItem('profile')
    } else {
      localStorage.setItem('profile', JSON.stringify(p))
    }
  }

  async function login(studentId, password) {
    const res = await authApi.login({ userId: studentId, password })
    setAuth(res.token, res.role, res.data)
    if (res.managedCanteenId) {
      managedCanteenId.value = res.managedCanteenId
      managedCanteenName.value = res.managedCanteenName || ''
      managedWindows.value = res.managedWindows || []
      localStorage.setItem('managedCanteenId', JSON.stringify(res.managedCanteenId))
      localStorage.setItem('managedCanteenName', res.managedCanteenName || '')
      localStorage.setItem('managedWindows', JSON.stringify(res.managedWindows || []))
    }
    // 兼容旧的单窗口模式
    if (res.managedWindowId && !res.managedCanteenId) {
      managedWindowId.value = res.managedWindowId
      managedWindowName.value = res.managedWindowName || ''
      localStorage.setItem('managedWindowId', JSON.stringify(res.managedWindowId))
      localStorage.setItem('managedWindowName', res.managedWindowName || '')
    }
    return res
  }

  async function register(data) {
    const res = await authApi.register(data)
    setAuth(res.token, res.role, res.data)
    return res
  }

  async function logout() {
    try {
      await authApi.logout()
    } catch {
      // 即使后端调用失败，也继续清除本地状态
    }
    token.value = ''
    role.value = ''
    profile.value = null
    managedWindowId.value = null
    managedCanteenId.value = null
    managedWindows.value = []
    localStorage.removeItem('token')
    localStorage.removeItem('managedWindowId')
    localStorage.removeItem('managedCanteenId')
    localStorage.removeItem('managedWindows')
    localStorage.removeItem('role')
    localStorage.removeItem('profile')
  }

  return { token, role, profile, managedWindowId, managedWindowName, isLoggedIn, isStudent, isCanteenAdmin, isSystemAdmin, login, register, logout }
})
