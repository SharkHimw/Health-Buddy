import { createWorkoutApi } from './workouts.js'

function planPayload({ id, title, period, periodKey, startDate, endDate, revision, type, total, metric, mealWindows, checkIns, tasks }) {
  return {
    id, title, period, periodKey, startDate, endDate, revision,
    details: { type, total, metric, mealWindows, checkIns, tasks },
  }
}

function unpackPlan({ details, ...plan }) {
  return { ...plan, ...details }
}

export function createHealthApi(request) {
  const workoutApi = createWorkoutApi({ request })

  function write(path, method, payload) {
    return request(path, {
      method,
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
    })
  }

  function remove(path, id) {
    return request(`${path}?${new URLSearchParams({ id })}`, { method: 'DELETE' })
  }

  function asWorkout(record) {
    return { distanceKm: null, estimatedCalories: null, ...record, kind: 'workout', source: '浏览器计时' }
  }

  function asMeal(record) {
    return { ...record, kind: 'meal' }
  }

  async function read() {
    const [workouts, meals, plans] = await Promise.all([
      workoutApi.list(), request('/api/meals'), request('/api/plans'),
    ])
    return { entries: [...workouts.map(asWorkout), ...meals.map(asMeal)], plans: plans.map(unpackPlan) }
  }

  async function saveEntry(entry, { importing = false } = {}) {
    if (entry.kind === 'workout') return asWorkout(await workoutApi.save(entry))
    const { id, at, items, source, estimatedCalories, sharedWithPet } = entry
    const path = importing ? '/api/meals?importing=true' : '/api/meals'
    return asMeal(await write(path, 'POST', { id, at, items, source, estimatedCalories, sharedWithPet }))
  }

  async function savePlan(plan, { create = false, importing = false } = {}) {
    const path = importing ? '/api/plans?importing=true' : '/api/plans'
    return unpackPlan(await write(path, create ? 'POST' : 'PUT', planPayload(plan)))
  }

  return {
    read, saveEntry, savePlan, workoutRoute: workoutApi.route,
    removeEntry: entry => remove(entry.kind === 'workout' ? '/api/workouts' : '/api/meals', entry.id),
    removePlan: id => remove('/api/plans', id),
  }
}
