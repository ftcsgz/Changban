import { ref } from 'vue'
import { completeSchedule, createSchedule, getTodaySchedules } from '@/api/schedule'

export function useSchedule() {
  const todaySchedules = ref([])
  const schedulesLoading = ref(false)

  const loadTodaySchedules = async (userId, config) => {
    schedulesLoading.value = true
    try {
      const response = await getTodaySchedules(userId, config)
      todaySchedules.value = Array.isArray(response) ? response : []
      return response
    } finally {
      schedulesLoading.value = false
    }
  }

  const addSchedule = (data, config) => createSchedule(data, config)

  const finishSchedule = (id, data, config) => completeSchedule(id, data, config)

  return {
    todaySchedules,
    schedulesLoading,
    loadTodaySchedules,
    addSchedule,
    finishSchedule
  }
}
