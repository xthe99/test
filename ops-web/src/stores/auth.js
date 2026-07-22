import { defineStore } from 'pinia'
import { login as apiLogin, me } from '../api'

export const useAuthStore = defineStore('auth', {
  state: () => ({
    token: localStorage.getItem('ops_token') || '',
    username: '',
    displayName: '',
    roles: []
  }),
  getters: {
    isLogin: (s) => !!s.token,
    isSre: (s) => s.roles.includes('ADMIN') || s.roles.includes('SRE')
  },
  actions: {
    async login(username, password) {
      const res = await apiLogin(username, password)
      this.token = res.data.token
      this.username = res.data.username
      this.displayName = res.data.displayName
      this.roles = res.data.roles || []
      localStorage.setItem('ops_token', this.token)
    },
    async fetchMe() {
      if (!this.token) return
      const res = await me()
      this.username = res.data.username
      this.displayName = res.data.displayName
      this.roles = res.data.roles || []
    },
    logout() {
      this.token = ''
      this.username = ''
      this.roles = []
      localStorage.removeItem('ops_token')
    }
  }
})
