import { ref, watch, onScopeDispose } from 'vue'
import { getExerciseLogs, getSleepLogs, getSpo2Logs, getWeightLogs } from '@/api/health'

export const metrics = {
  sleep: {
    label: '睡眠',
    key: 'sleepMinutes',
    request: getSleepLogs,
    format: (minutes) => {
      const hours = Math.floor(minutes / 60)
      const rest = minutes % 60
      return hours ? `${hours}小时${rest ? rest + '分' : ''}` : `${rest} 分钟`
    }
  },
  exercise: {
    label: '步数',
    key: 'steps',
    request: getExerciseLogs,
    format: (steps) => `${steps.toLocaleString('zh-CN')} 步`
  },
  spo2: { label: '血氧', key: 'spo2', request: getSpo2Logs, format: (spo2) => `${spo2}%` },
  weight: { label: '体重', key: 'weightKg', request: getWeightLogs, format: (kg) => `${kg} kg` }
}

export function formatMetric(type, row) {
  const metric = metrics[type]
  const value = row?.[metric.key]
  if (value == null || value === '' || !Number.isFinite(Number(value))) return '未记录'
  return metric.format(Number(value))
}

// 成员、指标或日期范围改变时，清空旧结果，只接收最后一次请求的数据。
export function useRecords(query) {
  const rows = ref([])
  const loading = ref(false)
  const failed = ref(false)
  const session = localStorage.getItem('authToken')
  let version = 0
  async function refresh() {
    const request = ++version
    const current = () => version === request && session === localStorage.getItem('authToken')
    const { load, id, params } = query()
    rows.value = []
    loading.value = true
    failed.value = false
    try {
      const list = await load(id, { params, skipLoading: true, skipErrorMessage: true })
      if (!current()) return
      if (!Array.isArray(list) || list.some((row) => row.userId != null && row.userId !== id))
        throw new Error('记录信息不完整')
      rows.value = list
    } catch {
      if (current()) failed.value = true
    } finally {
      if (current()) loading.value = false
    }
  }
  watch(query, refresh, { immediate: true })
  onScopeDispose(() => {
    version++
  })
  return { rows, loading, failed, refresh }
}
