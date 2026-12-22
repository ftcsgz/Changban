import { ref } from 'vue'
import { getHealthRecords } from '@/api/health'
import { buildHealthRecordsQuery } from '@/utils/healthRecords'

export function useHealthTrend() {
  let version = 0
  const healthRecords = ref([])
  const chartLoading = ref(false)
  const healthChartEmpty = ref(true)
  const currentHealthType = ref('BP')
  const currentRange = ref('week')
  const healthDateRange = ref(null)

  const loadHealthTrend = async (userId, config = {}) => {
    if (!userId) return []

    const current = ++version
    healthRecords.value = []
    chartLoading.value = true
    try {
      const response = await getHealthRecords(userId, {
        ...config,
        params: buildHealthRecordsQuery(
          currentHealthType.value,
          currentRange.value,
          healthDateRange.value
        )
      })
      if (current !== version) return []
      healthRecords.value = response || []
      healthChartEmpty.value = healthRecords.value.length === 0
      return healthRecords.value
    } finally {
      if (current === version) chartLoading.value = false
    }
  }

  const setHealthType = (type) => {
    currentHealthType.value = type
  }

  const setRange = (range) => {
    currentRange.value = range
    healthDateRange.value = null
  }

  const onHealthDateRangeChange = (range) => {
    healthDateRange.value = range
  }

  return {
    healthRecords,
    chartLoading,
    healthChartEmpty,
    currentHealthType,
    currentRange,
    healthDateRange,
    loadHealthTrend,
    setHealthType,
    setRange,
    onHealthDateRangeChange
  }
}
