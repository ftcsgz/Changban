import { dayKey } from '@/utils/day'
import { ref } from 'vue'
import { createHealthRecord } from '@/api/health'

const createDefaultHealthRecord = (type = 'BP') => ({
  type,
  systolic: null,
  diastolic: null,
  value: null,
  recordDate: dayKey()
})

export function useHealthRecords() {
  const addHealthDialogVisible = ref(false)
  const submitting = ref(false)
  const newHealthRecord = ref(createDefaultHealthRecord())

  const showAddHealthRecordDialog = (type = 'BP') => {
    newHealthRecord.value = createDefaultHealthRecord(type)
    addHealthDialogVisible.value = true
  }

  const submitHealthRecord = async (userId, config) => {
    submitting.value = true
    try {
      const record = newHealthRecord.value

      if (record.type === 'BP') {
        if (!record.systolic || !record.diastolic) {
          return { ok: false, validation: 'BP_REQUIRED' }
        }
      } else if (!record.value) {
        return { ok: false, validation: 'VALUE_REQUIRED' }
      }

      const payload = {
        userId: Number(userId),
        recordDate: record.recordDate,
        type: record.type
      }

      if (record.type === 'BP') {
        payload.systolic = record.systolic
        payload.diastolic = record.diastolic
      } else {
        payload.value = record.value
        payload.unit = record.type === 'GLUCOSE' ? 'mmol/L' : 'bpm'
      }

      const response = await createHealthRecord(payload, config)
      return { ok: true, payload, response }
    } finally {
      submitting.value = false
    }
  }

  return {
    newHealthRecord,
    addHealthDialogVisible,
    submitting,
    showAddHealthRecordDialog,
    submitHealthRecord
  }
}
