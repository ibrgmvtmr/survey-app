import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import api from '@/api/axios'
import router from '@/router'

export const useAuthStore = defineStore('auth', () => {
  const token = ref(localStorage.getItem('token') || null)
  const user = ref(null)

  const isLoggedIn = computed(() => !!token.value)
  const isAdmin = computed(() => user.value?.role === 'ADMIN')

  async function login(credentials) {
    const { data } = await api.post('/auth/login', credentials)
    setAuth(data)
  }

  async function register(data) {
    const resp = await api.post('/auth/register', data)
    setAuth(resp.data)
  }

  function setAuth(data) {
    token.value = data.token
    localStorage.setItem('token', data.token)
    user.value = { username: data.username, role: data.role }
  }

  async function fetchMe() {
    if (!token.value) return
    try {
      const { data } = await api.get('/auth/me')
      user.value = data
    } catch {
      logout()
    }
  }

  function logout() {
    token.value = null
    user.value = null
    localStorage.removeItem('token')
    router.push({ name: 'Login' })
  }

  return { token, user, isLoggedIn, isAdmin, login, register, fetchMe, logout }
})
