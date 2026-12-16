import { readonly, ref } from 'vue'
import { ApiError, createApiClient } from '../api/client.js'

export const authKey = Symbol('auth')

export function createAuth() {
  const client = createApiClient()
  const user = ref(null)
  const restoring = ref(true)
  const message = ref('')

  function clearUser(reason = '') {
    user.value = null
    message.value = reason
    client.clearCsrf()
  }

  async function restore() {
    restoring.value = true
    try {
      user.value = await client.request('/api/auth/me')
      message.value = ''
    } catch (error) {
      clearUser(error.status === 401 ? '' : error.message)
    } finally {
      restoring.value = false
    }
  }

  async function authenticate(mode, fields) {
    const profile = await client.request(`/api/auth/${mode}`, {
      method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(fields),
    })
    client.clearCsrf()
    message.value = ''
    user.value = profile
  }

  function forUser(id) {
    return async (path, options = {}) => {
      if (user.value?.id !== id) throw new ApiError('账号已切换，请重新打开页面', 401)
      const headers = new Headers(options.headers)
      headers.set('X-User-Id', id)
      try {
        return await client.request(path, { ...options, headers })
      } catch (error) {
        if (error.status === 401 && user.value?.id === id) clearUser(error.message)
        throw error
      }
    }
  }

  async function updateProfile({ nickname, petName, avatarUrl, avatarFile }) {
    const id = user.value?.id
    const request = forUser(id)
    if (avatarFile) {
      const body = new FormData()
      body.append('file', avatarFile)
      const uploaded = await request('/api/auth/avatar', { method: 'POST', body })
      avatarUrl = uploaded.avatarUrl
    }
    const profile = await request('/api/auth/me', {
      method: 'PUT', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ nickname, petName, avatarUrl: avatarUrl ?? null }),
    })
    if (user.value?.id === id) user.value = profile
  }

  async function adoptPet({ species, name }) {
    const id = user.value?.id
    const profile = await forUser(id)('/api/auth/pet', {
      method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ species, name }),
    })
    if (user.value?.id === id) user.value = profile
  }

  async function logout() {
    const id = user.value?.id
    if (!id) return
    await forUser(id)('/api/auth/logout', { method: 'POST' })
    if (user.value?.id === id) clearUser('已退出登录，可以切换账号')
  }

  return {
    user: readonly(user), restoring: readonly(restoring), message: readonly(message), restore, forUser,
    login: fields => authenticate('login', fields), register: fields => authenticate('register', fields),
    developmentLogin: () => authenticate('dev-login', {}),
    updateProfile, adoptPet, logout,
  }
}
