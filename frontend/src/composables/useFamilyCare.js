import { computed, onScopeDispose, ref } from 'vue'
import { getFamilyElderInsight, getFamilyElders } from '@/api/family'

const requestOptions = { skipLoading: true, skipErrorMessage: true }
const selectionKey = 'familySelectedElderId'

export function useFamilyCare({ withInsight = true } = {}) {
  const elders = ref([])
  const selectedElderId = ref(null)
  const selectedElder = computed(() =>
    elders.value.find((item) => item.id === selectedElderId.value)
  )
  const loading = ref(true)
  const membersError = ref('')
  const insight = ref(null)
  const insightLoading = ref(false)
  const insightError = ref('')
  const session = localStorage.getItem('authToken')
  let disposed = false
  const currentSession = () => !disposed && session === localStorage.getItem('authToken')
  let membersVersion = 0
  let insightVersion = 0

  onScopeDispose(() => {
    disposed = true
    membersVersion++
    insightVersion++
  })

  function clearInsight() {
    insightVersion++
    insight.value = null
    insightError.value = ''
    insightLoading.value = false
  }

  async function loadInsight(background = false) {
    const elderId = selectedElderId.value
    if (!elderId || !withInsight || !currentSession()) return
    const version = ++insightVersion
    const current = () => version === insightVersion && currentSession()
    if (background !== true || (!insight.value && !insightError.value)) {
      insightLoading.value = true
      insightError.value = ''
    }
    try {
      const data = await getFamilyElderInsight(elderId, requestOptions)
      if (!current()) return
      if (
        data?.elderId !== elderId ||
        typeof data.checkedInToday !== 'boolean' ||
        !Number.isSafeInteger(data.pendingHelpCount) ||
        data.pendingHelpCount < 0
      ) {
        throw new Error('家庭近况数据不完整')
      }
      insightError.value = ''
      insight.value = data
    } catch {
      if (current()) {
        insight.value = null
        insightError.value = '暂时无法读取近况，请重试。'
      }
    } finally {
      if (current()) insightLoading.value = false
    }
  }

  async function selectElder(id) {
    if (
      !currentSession() ||
      !elders.value.some((item) => item.id === id) ||
      selectedElderId.value === id
    )
      return
    clearInsight()
    selectedElderId.value = id
    localStorage.setItem(selectionKey, String(id))
    await loadInsight()
  }

  async function loadElders(background = false) {
    if (!currentSession()) return
    const version = ++membersVersion
    const current = () => version === membersVersion && currentSession()
    if (background !== true) loading.value = true
    try {
      const data = await getFamilyElders(requestOptions)
      if (!current()) return
      if (!Array.isArray(data) || data.some((elder) => !Number.isSafeInteger(elder?.id)))
        throw new Error('家庭成员信息不完整')
      membersError.value = ''
      elders.value = data
      // Other tabs may be viewing a different parent. Only use saved selection on entry.
      const previous = selectedElderId.value ?? Number(localStorage.getItem(selectionKey))
      const selected = data.find((elder) => elder.id === previous) ?? data[0]
      if (!selected) {
        selectedElderId.value = null
        localStorage.removeItem(selectionKey)
        clearInsight()
      } else if (selected.id === selectedElderId.value) {
        void loadInsight(true)
      } else {
        void selectElder(selected.id)
      }
    } catch {
      if (current()) membersError.value = '无法读取家庭成员，请检查网络后重试。'
    } finally {
      if (current()) loading.value = false
    }
  }

  function onFamilyEvent({ type, elderId, action, dayChanged }) {
    if (!currentSession()) return
    if (dayChanged) clearInsight()
    if (type === 'binding' || type === 'sync') {
      if (type === 'binding' && action === 'unbound') {
        // Close any open confirmation for the removed member before the next request.
        elders.value = elders.value.filter((item) => item.id !== elderId)
        if (selectedElderId.value === elderId) {
          clearInsight()
          selectedElderId.value = null
          loading.value = true
        }
        if (Number(localStorage.getItem(selectionKey)) === elderId)
          localStorage.removeItem(selectionKey)
      }
      void loadElders(true)
    } else if (elderId === selectedElderId.value) {
      void loadInsight(true)
    }
  }

  return {
    elders,
    selectedElderId,
    selectedElder,
    loading,
    membersError,
    insight,
    insightLoading,
    insightError,
    loadElders,
    selectElder,
    onFamilyEvent,
    loadInsight
  }
}
