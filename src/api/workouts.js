// 与 Spring Boot 的 { code, message, data } 格式保持一致。
import { createApiClient } from './client.js'

export function createWorkoutApi({ fetchImpl = globalThis.fetch, timeoutMs = 8000, request: authenticatedRequest } = {}) {
  const request = authenticatedRequest ?? createApiClient({ fetchImpl, timeoutMs, csrf: false }).request

  return {
    async list(type = '') {
      const query = type ? `?${new URLSearchParams({ type })}` : ''
      const data = await request(`/api/workouts${query}`)
      if (!Array.isArray(data)) throw new Error('后端返回的运动列表格式不正确')
      return data
    },
    async save(record) {
      const payload = {
        id: record.id,
        type: record.type,
        startedAt: record.startedAt,
        at: record.at,
        elapsedSeconds: record.elapsedSeconds,
        distanceKm: record.distanceKm ?? null,
        estimatedCalories: record.estimatedCalories ?? null,
      }
      const data = await request('/api/workouts', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload),
      })
      if (!data || typeof data !== 'object' || Array.isArray(data) || !data.id) {
        throw new Error('后端返回的运动记录格式不正确')
      }
      return data
    },
  }
}
