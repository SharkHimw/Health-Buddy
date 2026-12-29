import { apiUrl } from './endpoint.js'

export class ApiError extends Error {
  constructor(message, status = 0, code = status) {
    super(message)
    this.status = status
    this.code = code
  }
}

export function createApiClient({ fetchImpl = globalThis.fetch, timeoutMs = 8000, csrf = true } = {}) {
  let csrfPromise = null

  function clearCsrf() {
    csrfPromise = null
  }

  async function send(path, options = {}) {
    const { timeoutMs: requestTimeout = timeoutMs, signal, ...fetchOptions } = options
    const controller = new AbortController()
    const cancel = () => controller.abort()
    if (signal?.aborted) cancel()
    else signal?.addEventListener('abort', cancel, { once: true })
    const timer = setTimeout(() => controller.abort(), requestTimeout)
    try {
      const response = await fetchImpl(apiUrl(path), { ...fetchOptions, credentials: 'include', signal: controller.signal })
      let body
      try {
        body = await response.json()
      } catch {
        throw new ApiError(response.ok ? '后端返回的数据格式不正确' : `后端请求失败（HTTP ${response.status}）`, response.status)
      }
      if (!response.ok || !Number.isInteger(body?.code) || body.code < 200 || body.code >= 300) {
        throw new ApiError(body?.message || `后端请求失败（HTTP ${response.status}）`, response.status, body?.code)
      }
      return body.data
    } catch (error) {
      if (signal?.aborted) throw new ApiError('本次请求已取消')
      if (controller.signal.aborted) throw new ApiError('连接后端超时，请稍后重试')
      if (error instanceof TypeError) throw new ApiError('无法连接后端，请确认后端已启动后重试')
      throw error
    } finally {
      clearTimeout(timer)
      signal?.removeEventListener('abort', cancel)
    }
  }

  async function getCsrf() {
    if (!csrfPromise) {
      const pending = send('/api/auth/csrf').then(value => {
        if (!value?.token || !value?.headerName) throw new ApiError('无法获取页面安全凭证，请刷新后重试')
        return value
      })
      csrfPromise = pending
      pending.catch(() => { if (csrfPromise === pending) clearCsrf() })
    }
    return csrfPromise
  }

  async function request(path, options = {}) {
    const needsCsrf = csrf && !['GET', 'HEAD', 'OPTIONS'].includes((options.method || 'GET').toUpperCase())
    async function attempt() {
      const headers = new Headers(options.headers)
      if (needsCsrf) {
        const token = await getCsrf()
        headers.set(token.headerName, token.token)
      }
      return send(path, { ...options, headers })
    }
    try {
      return await attempt()
    } catch (error) {
      // 仅在服务端明确表示 CSRF 失效、业务尚未执行时重试一次。
      if (!needsCsrf || error.code !== 419) throw error
      clearCsrf()
      return attempt()
    }
  }

  return { request, clearCsrf }
}
