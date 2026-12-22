import { ref } from 'vue'
import {
  createCheckin,
  createHelpLog,
  getHelpLogs,
  getTodayCheckinStatus,
  getEmergencyContacts,
  createEmergencyContact,
  updateEmergencyContact,
  deleteEmergencyContact
} from '@/api/safety'

export function useSafety() {
  const hasCheckedInToday = ref(false)
  const checkinTime = ref(null)
  const checkinLoading = ref(false)
  const emergencyLoading = ref(false)
  const helpLogEntries = ref([])
  const helpLogsLoading = ref(false)
  const emergencyContacts = ref([])
  const contactsLoading = ref(false)
  const contactsError = ref('')
  const contactSaving = ref(false)
  const contactDeletingId = ref(null)
  let contactsVersion = 0
  let contactLoadVersion = 0
  const contactConfig = { skipErrorMessage: true }

  function resetContacts() {
    contactsVersion += 1
    contactLoadVersion += 1
    emergencyContacts.value = []
    contactsError.value = ''
    contactsLoading.value = false
    contactSaving.value = false
    contactDeletingId.value = null
  }

  function contactContext() {
    const version = contactsVersion
    const token = localStorage.getItem('authToken')
    return () => version === contactsVersion && token === localStorage.getItem('authToken')
  }

  async function loadContacts() {
    const current = contactContext()
    const loadVersion = ++contactLoadVersion
    contactsLoading.value = true
    contactsError.value = ''
    try {
      const records = await getEmergencyContacts(contactConfig)
      if (current() && loadVersion === contactLoadVersion) emergencyContacts.value = records
    } catch (error) {
      if (current() && loadVersion === contactLoadVersion) {
        emergencyContacts.value = []
        contactsError.value = error.message || '联系人读取失败，请重试'
      }
    } finally {
      if (current() && loadVersion === contactLoadVersion) contactsLoading.value = false
    }
  }

  async function addContact(data, id = null) {
    if (contactSaving.value || contactsLoading.value) return false
    const current = contactContext()
    contactSaving.value = true
    try {
      const saved = id
        ? await updateEmergencyContact(id, data, contactConfig)
        : await createEmergencyContact(data, contactConfig)
      if (!current()) return false
      emergencyContacts.value = [
        ...emergencyContacts.value.filter((c) => c.id !== saved.id),
        saved
      ].sort((a, b) => a.priorityOrder - b.priorityOrder)
      return true
    } finally {
      if (current()) contactSaving.value = false
    }
  }

  async function removeContact(id) {
    if (contactDeletingId.value != null) return false
    const current = contactContext()
    contactDeletingId.value = id
    try {
      await deleteEmergencyContact(id, contactConfig)
      if (!current()) return false
      emergencyContacts.value = emergencyContacts.value.filter((item) => item.id !== id)
      return true
    } finally {
      if (current()) contactDeletingId.value = null
    }
  }

  let checkinVersion = 0,
    helpVersion = 0
  const loadCheckinStatus = async (config) => {
    const version = ++checkinVersion
    const response = await getTodayCheckinStatus(config)
    if (version !== checkinVersion) return response
    hasCheckedInToday.value = response?.hasCheckedIn === true
    checkinTime.value = response?.checkinTime || null
    return response
  }

  const checkin = async (data, config) => {
    checkinLoading.value = true
    try {
      return await createCheckin(data, config)
    } finally {
      checkinLoading.value = false
    }
  }

  const loadHelpLogs = async (userId, config) => {
    const version = ++helpVersion
    if (!config?.skipLoading) helpLogsLoading.value = true
    try {
      const response = await getHelpLogs(userId, config)
      if (version !== helpVersion) return response
      helpLogEntries.value = Array.isArray(response) ? response : []
      return response
    } finally {
      if (version === helpVersion) helpLogsLoading.value = false
    }
  }

  const createHelp = async (data, config) => {
    emergencyLoading.value = true
    try {
      return await createHelpLog(data, config)
    } finally {
      emergencyLoading.value = false
    }
  }

  return {
    emergencyContacts,
    contactsLoading,
    contactsError,
    contactSaving,
    contactDeletingId,
    resetContacts,
    loadContacts,
    addContact,
    removeContact,
    hasCheckedInToday,
    checkinTime,
    checkinLoading,
    emergencyLoading,
    helpLogEntries,
    helpLogsLoading,
    loadCheckinStatus,
    checkin,
    loadHelpLogs,
    createHelp
  }
}
