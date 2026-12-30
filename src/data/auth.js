import { readonly, ref } from 'vue'
import { registerPlugin } from '@capacitor/core'
import { ApiError, createApiClient } from '../api/client.js'
import { androidDebug } from '../api/endpoint.js'

export const authKey = Symbol('auth')
const demoStore = androidDebug ? registerPlugin('DemoSession') : null

export function createAuth() {
  const client = createApiClient()
  const user = ref(null)
  const restoring = ref(true)
  const message = ref('')
  let renewing = null
  let demoId = ''

  async function rememberDemo(id = '') {
    if (!demoStore) return
    demoId = id
    await demoStore.save({ id })
  }

  function clearUser(reason = '') {
    user.value = null
    message.value = reason
    client.clearCsrf()
  }

  // 仅记住体验账号的选择。身份仍由后端验证，账号切换时由 X-User-Id 阻止覆盖会话。
  async function renewDemo(id) {
    client.clearCsrf()
    try {
      const profile = await client.request('/api/auth/dev-login', {
        method: 'POST', headers: { 'X-User-Id': id },
      })
      client.clearCsrf()
      if (profile.id !== id) throw new ApiError('体验账号已变更，请重新登录', 401)
      user.value = profile
      message.value = ''
    } catch (error) {
      if ([401, 403, 404].includes(error.status)) {
        await rememberDemo()
        if (user.value?.id === id) clearUser(error.message)
      }
      throw error
    }
  }

  async function restoreSession() {
    if (demoStore) demoId = (await demoStore.read()).id
    try {
      user.value = await client.request('/api/auth/me')
      if (demoId && demoId !== user.value.id) await rememberDemo()
      message.value = ''
    } catch (error) {
      if (error.status !== 401 || !demoId) throw error
      await renewDemo(demoId)
    }
  }

  async function restore() {
    restoring.value = true
    try {
      await restoreSession()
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
    await rememberDemo(mode === 'dev-login' ? profile.id : '')
    message.value = ''
    user.value = profile
  }

  function forUser(id) {
    return async (path, options = {}) => {
      if (user.value?.id !== id) throw new ApiError('账号已切换，请重新打开页面', 401)
      const headers = new Headers(options.headers)
      headers.set('X-User-Id', id)
      const previous = user.value
      const send = () => client.request(path, { ...options, headers })
      try {
        return await send()
      } catch (error) {
        if (error.status !== 401 || user.value?.id !== id) throw error
        if (!demoId || demoId !== id) {
          clearUser(error.message)
          throw error
        }
        // 回到前台会并发刷新多个模块。迟到的 401 直接使用已恢复的会话。
        if (user.value === previous) {
          renewing ??= renewDemo(id).finally(() => { renewing = null })
          await renewing
        }
        // 不自动重放写操作。
        if (user.value?.id !== id || (options.method ?? 'GET').toUpperCase() !== 'GET') throw error
        return send()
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
    await rememberDemo()
    if (renewing) await renewing.catch(() => {})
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
