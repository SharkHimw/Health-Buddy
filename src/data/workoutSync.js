import { computed, ref } from 'vue'
import { createWorkoutApi } from '../api/workouts.js'

export const workoutSyncKey = Symbol('workoutSync')
const isWorkout = record => record.kind === 'workout' && ['run', 'walk'].includes(record.type)

export function createWorkoutSync({ api = createWorkoutApi() } = {}) {
  const records = ref([])
  const type = ref('')
  const loading = ref(false)
  const activeUploads = ref(0)
  const uploading = computed(() => activeUploads.value > 0)
  const error = ref('')
  const message = ref('')
  let latestRequest = 0
  let disposed = false

  async function refresh(nextType = type.value) {
    if (disposed) return false
    // 切换类型后不沿用旧列表，避免请求失败时在“步行”下显示跑步记录。
    if (nextType !== type.value) records.value = []
    type.value = nextType
    const requestId = ++latestRequest
    loading.value = true
    error.value = ''
    try {
      const result = await api.list(nextType)
      if (requestId === latestRequest) records.value = result
      return true
    } catch (failure) {
      if (requestId === latestRequest) error.value = failure.message
      return false
    } finally {
      if (requestId === latestRequest) loading.value = false
    }
  }

  async function uploadAll(entries) {
    if (disposed) return { uploaded: 0, failed: [] }
    const workouts = entries.filter(isWorkout)
    activeUploads.value++
    error.value = ''
    message.value = ''
    const failed = []
    let uploaded = 0
    let lastError = ''
    try {
      for (const record of workouts) {
        if (disposed) break
        try {
          await api.save(record)
          uploaded++
        } catch (failure) {
          failed.push(record)
          lastError = failure.message
        }
      }
      if (disposed) return { uploaded, failed }
      // 展示 GET 返回的真实列表，不能直接拿本地记录填充后端页面。
      if (uploaded) await refresh()
      message.value = workouts.length ? `已上传 ${uploaded} 条运动记录` : '没有可上传的跑步或步行记录'
      if (failed.length) error.value = `${failed.length} 条记录同步未成功：${lastError}。恢复网络或下次登录时会重新同步。`
      return { uploaded, failed }
    } finally {
      activeUploads.value--
    }
  }

  function dispose() {
    disposed = true
    latestRequest++
    records.value = []
  }

  return { records, type, loading, uploading, error, message, refresh, uploadAll, dispose, upload: record => uploadAll([record]) }
}
