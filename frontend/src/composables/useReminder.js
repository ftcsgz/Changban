import { ref } from 'vue'
import { createReminder, deleteReminder, getReminders, markReminderTaken } from '@/api/reminder'

export function useReminder() {
  const reminders = ref([])
  const remindersLoading = ref(false)
  const remindersSyncing = ref(false)
  const reminderTakingId = ref(null)
  let requestVersion = 0
  let ownerVersion = 0
  let ownerId = null

  const resetReminders = () => {
    requestVersion++
    ownerVersion++
    ownerId = null
    reminders.value = []
    remindersLoading.value = false
    remindersSyncing.value = false
    reminderTakingId.value = null
  }

  async function loadReminders(userId, config, background = false) {
    const switched = String(ownerId) !== String(userId)
    if (switched) resetReminders()
    ownerId = userId
    const version = ++requestVersion
    const token = localStorage.getItem('authToken')
    const current = () => version === requestVersion && token === localStorage.getItem('authToken')
    // A reconnect should leave the list mounted. Only the initial load needs a placeholder.
    if (switched || !background) remindersLoading.value = true
    remindersSyncing.value = true
    try {
      const response = await getReminders(userId, config)
      if (!current()) return null
      if (
        !Array.isArray(response) ||
        response.some(
          (item) =>
            !item?.id ||
            Number(item.userId) !== Number(userId) ||
            !item.medicineName ||
            !item.reminderTime
        )
      )
        throw new Error('用药提醒信息不完整，请重新加载。')
      reminders.value = response
      return response
    } catch (error) {
      if (!current()) return null
      throw error
    } finally {
      if (current()) {
        remindersLoading.value = false
        remindersSyncing.value = false
      }
    }
  }

  const addReminder = (data, config) => createReminder(data, config)
  const removeReminder = (id, config) => deleteReminder(id, config)

  async function takeReminder(id, data, config) {
    const owner = ownerVersion
    reminderTakingId.value = id
    try {
      return await markReminderTaken(id, data, config)
    } finally {
      if (owner === ownerVersion) reminderTakingId.value = null
    }
  }

  return {
    reminders,
    resetReminders,
    remindersLoading,
    remindersSyncing,
    reminderTakingId,
    loadReminders,
    addReminder,
    removeReminder,
    takeReminder
  }
}
