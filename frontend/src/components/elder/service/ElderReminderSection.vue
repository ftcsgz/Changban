<template>
  <section
    class="elder-reminder-section"
    :class="{
      'elder-reminder-section--mode': elderMode,
      'elder-reminder-section--compact-family': compactFamilyLayout
    }"
  >
    <header>
      <div>
        <h2>用药提醒</h2>
      </div>
      <div class="elder-reminder-section__header-actions">
        <el-button type="primary" :disabled="operationBlocked" @click="editItem()">
          新增提醒
        </el-button>
      </div>
    </header>
    <div
      v-if="!loadError && !remindersLoading && reminders.length"
      class="elder-reminder-section__summary"
      aria-label="今日用药摘要"
    >
      <div>
        <span>今日提醒</span>
        <strong>{{ reminderSummary.total }} 项</strong>
      </div>
      <div>
        <span>已确认</span>
        <strong>{{ reminderSummary.completed }} 项</strong>
      </div>
      <div>
        <span>未确认</span>
        <strong>{{ reminderSummary.pending }} 项</strong>
      </div>
    </div>
    <el-input
      v-if="!loadError && reminders.length"
      aria-label="搜索药品名称或提醒时间"
      :model-value="searchQuery"
      clearable
      placeholder="搜索药品名称或提醒时间"
      @update:model-value="emit('update:searchQuery', $event)"
    />
    <p v-if="remindersLoading" role="status">正在加载用药提醒…</p>
    <div v-else-if="loadError" role="alert">
      <p>{{ loadError }}</p>
      <el-button @click="refresh('retry')">重新加载提醒</el-button>
    </div>
    <el-empty v-else-if="!reminders.length" :image-size="64">
      <template #description>
        <div class="elder-reminder-section__empty-copy">
          <strong>暂无用药提醒</strong>
          <p>添加提醒后，可在站内查看用药时间。</p>
        </div>
      </template>
    </el-empty>
    <el-empty
      v-else-if="!visibleReminders.length && !remindersLoading"
      description="没有找到匹配的提醒"
      :image-size="64"
    />
    <ul v-else class="elder-reminder-section__list" aria-label="用药提醒列表">
      <li
        v-for="item in visibleReminders"
        :key="item.id"
        v-focus-task="task"
        :data-task="'med-' + item.id"
        tabindex="-1"
      >
        <div class="medicine">
          <strong>{{ item.medicineName }}</strong>
          <span>
            <time>{{ formatReminderTimeDisplay(item.reminderTime) }}</time>
            {{ item.dosage || '' }}
          </span>
        </div>
        <div class="elder-reminder-section__actions">
          <el-tag v-if="isReminderTakenToday(item)" type="success" size="large">今日已确认</el-tag>
          <el-button
            v-else
            type="success"
            :loading="reminderTakingId === item.id"
            :disabled="operationBlocked"
            @click="take(item.id)"
          >
            {{ elderMode ? '确认已服' : '代记已服' }}
          </el-button>
          <el-button text type="primary" :disabled="operationBlocked" @click="editItem(item)">
            编辑
          </el-button>
          <el-button
            text
            type="danger"
            :loading="removingId === item.id"
            :disabled="operationBlocked"
            @click="requestRemove(item)"
          >
            删除
          </el-button>
        </div>
      </li>
    </ul>
    <el-dialog
      v-model="addVisible"
      :title="editId ? '编辑用药提醒' : '新增用药提醒'"
      width="min(92vw, 420px)"
      :close-on-click-modal="!saving"
      :close-on-press-escape="!saving"
      :show-close="!saving"
    >
      <div v-if="loadError" class="conflict" role="alert">
        <p>无法核对最新提醒，填写的内容已保留。</p>
        <el-button :loading="remindersSyncing" @click="refresh('retry')">重新加载提醒</el-button>
      </div>
      <div v-else-if="editChanged" class="conflict" role="alert">
        <template v-if="latestEdit">
          <p>这条提醒已在其他设备更新。你的输入已保留，载入新内容将替换当前填写的内容。</p>
          <el-button :disabled="remindersSyncing" @click="editItem(latestEdit)">
            载入最新提醒
          </el-button>
        </template>
        <p v-else>这条提醒已被删除，无法保存。请取消编辑。</p>
      </div>
      <el-form label-position="top" :disabled="saving" novalidate @submit.prevent="add">
        <div class="reminder-owner">
          <strong>用药人 {{ elderName }}</strong>
          <p v-if="editOriginal">原提醒 {{ reminderDetails(editOriginal) }}</p>
        </div>
        <p v-if="takenAtEdit && !editChanged" role="status" class="taken-note">
          今天已确认服药，只能修改提醒时间。明天确认前可以修改药名或剂量。
        </p>
        <el-form-item label="药品名称" for="reminder-name">
          <el-input
            id="reminder-name"
            ref="nameInput"
            v-model="form.medicineName"
            :disabled="takenAtEdit"
            maxlength="100"
            required
            :aria-invalid="!!errors.name"
            :aria-describedby="errors.name ? 'reminder-name-error' : undefined"
            @input="errors.name = ''"
          />
          <p v-if="errors.name" id="reminder-name-error" role="alert" class="form-error">
            {{ errors.name }}
          </p>
        </el-form-item>
        <el-form-item label="提醒时间" for="reminder-time">
          <input
            id="reminder-time"
            ref="timeInput"
            v-model="form.reminderTime"
            type="time"
            aria-label="提醒时间"
            :aria-invalid="!!errors.time"
            :aria-describedby="errors.time ? 'reminder-time-error reminder-hint' : 'reminder-hint'"
            :disabled="saving"
            required
            class="time-input"
            @input="errors.time = ''"
          />
          <p v-if="errors.time" id="reminder-time-error" role="alert" class="form-error">
            {{ errors.time }}
          </p>
          <p id="reminder-hint" class="reminder-hint">
            每天请打开常伴查看。关闭网页后，手机不会收到用药提醒。
          </p>
        </el-form-item>
        <el-form-item label="剂量（选填）">
          <el-input v-model="form.dosage" :disabled="takenAtEdit" maxlength="100" />
        </el-form-item>
        <p v-if="errors.save && !loadError && !editChanged" role="alert" class="form-error">
          {{ errors.save }}
        </p>
      </el-form>
      <template #footer>
        <el-button :disabled="saving" @click="addVisible = false">取消</el-button>
        <el-button
          type="primary"
          :loading="saving"
          :disabled="operationBlocked || editChanged"
          @click="add"
        >
          保存
        </el-button>
      </template>
    </el-dialog>
  </section>
</template>

<script setup>
import { computed, onBeforeUnmount, reactive, ref, watch } from 'vue'
import { useCurrentDay, useFamilyEvents } from '@/composables/useFamilyEvents'
import { useReminder } from '@/composables/useReminder'
import {
  isReminderTakenToday as takenOn,
  normalizeReminderTimeForParse,
  formatReminderTimeDisplay,
  reminderConfirmationText,
  reminderDetails
} from '@/utils/reminderHelpers'
import { vFocusTask } from '@/utils/taskFocus'
import { message, confirmDialog } from '@/utils/feedback'

const props = defineProps({
  userId: { type: [Number, String], required: true },
  elderName: { type: String, required: true },
  task: { type: String, default: '' },
  elderMode: { type: Boolean, default: false },
  searchQuery: { type: String, default: '' },
  compactFamilyLayout: { type: Boolean, default: false }
})
const emit = defineEmits([
  'update:searchQuery',
  'reminder-added',
  'reminder-updated',
  'reminder-operation-failed',
  'reminder-delete-confirm-request',
  'updated'
])
const {
  reminders,
  remindersLoading,
  remindersSyncing,
  reminderTakingId,
  resetReminders,
  loadReminders,
  addReminder,
  removeReminder,
  takeReminder
} = useReminder()
const today = useCurrentDay()
const isReminderTakenToday = (item) => takenOn(item, today.value)
const addVisible = ref(false)
const form = reactive({ medicineName: '', reminderTime: '08:00', dosage: '' })
const errors = reactive({ name: '', time: '', save: '' })
const nameInput = ref(null)
const timeInput = ref(null)
const recorder = localStorage.getItem('userName') || '子女'
const editId = ref(null)
const editOriginal = ref(null)
const latestEdit = computed(() => reminders.value.find((item) => item.id === editId.value))
const editChanged = computed(
  () => editId.value != null && !matchesOriginal(editOriginal.value, latestEdit.value)
)
const takenAtEdit = computed(() => isReminderTakenToday(editOriginal.value))

// Replacing the list must never overwrite a draft or approve a changed prescription.
function matchesOriginal(before, now) {
  return (
    before &&
    now &&
    before.id === now.id &&
    before.medicineName === now.medicineName &&
    (before.dosage || '') === (now.dosage || '') &&
    JSON.stringify(before.reminderTime) === JSON.stringify(now.reminderTime) &&
    JSON.stringify(before.lastTakenDate) === JSON.stringify(now.lastTakenDate)
  )
}
function editItem(item) {
  if (operationBlocked.value) return
  Object.assign(errors, { name: '', time: '', save: '' })
  editOriginal.value = item || null
  editId.value = item?.id ?? null
  Object.assign(form, {
    medicineName: item?.medicineName || '',
    dosage: item?.dosage || '',
    reminderTime: normalizeReminderTimeForParse(item?.reminderTime) || '08:00'
  })
  addVisible.value = true
}
const loadError = ref('')
const saving = ref(false)
const removingId = ref(null)
const confirmingId = ref(null)
const writing = computed(
  () => saving.value || removingId.value != null || reminderTakingId.value != null
)
const operationBlocked = computed(
  () => remindersSyncing.value || !!loadError.value || writing.value || confirmingId.value != null
)
const requestConfig = { skipErrorMessage: true, skipLoading: true }
let confirmation = null
let syncAfterWrite = false
let latestRead
let scope = new AbortController()
let scopeToken = localStorage.getItem('authToken')
const isCurrent = (signal) => !signal.aborted && scopeToken === localStorage.getItem('authToken')

const visibleReminders = computed(() => {
  const query = props.searchQuery.trim().toLowerCase()
  const sorted = [...reminders.value].sort((a, b) =>
    normalizeReminderTimeForParse(a.reminderTime).localeCompare(
      normalizeReminderTimeForParse(b.reminderTime)
    )
  )
  if (!query) return sorted
  return sorted.filter((item) => {
    const medicineName = (item.medicineName || '').toLowerCase()
    const reminderTime = normalizeReminderTimeForParse(item.reminderTime).toLowerCase()
    return medicineName.includes(query) || reminderTime.includes(query)
  })
})

const reminderSummary = computed(() => {
  const total = reminders.value.length
  const completed = reminders.value.filter((item) => isReminderTakenToday(item)).length
  return { total, completed, pending: Math.max(total - completed, 0) }
})

function cancelConfirmation() {
  confirmation?.controller.abort()
  confirmation = null
  confirmingId.value = null
}

function beginConfirmation(item) {
  confirmingId.value = item.id
  confirmation = { item, controller: new AbortController() }
  return confirmation
}

async function confirmCurrent(pending) {
  // A change can arrive while a confirmation is open. Wait for the newest read.
  while (confirmation === pending && isCurrent(scope.signal) && remindersSyncing.value) {
    await latestRead
  }
  if (confirmation !== pending || !isCurrent(scope.signal)) return false
  const row = reminders.value.find((item) => item.id === pending.item.id)
  const valid = !loadError.value && matchesOriginal(pending.item, row)
  cancelConfirmation()
  return valid
}

function refresh(source = 'manual') {
  if (!isCurrent(scope.signal)) return
  if (writing.value) {
    syncAfterWrite = true
    return
  }
  latestRead = readList(source)
  return latestRead
}

async function readList(source) {
  const signal = scope.signal
  try {
    const records = await loadReminders(props.userId, requestConfig, source === 'live')
    if (!records || !isCurrent(signal)) return
    loadError.value = ''
    if (
      confirmation &&
      !matchesOriginal(
        confirmation.item,
        records.find((item) => item.id === confirmingId.value)
      )
    ) {
      cancelConfirmation()
      message.warning('这条提醒已更新，请重新核对。')
    }
    emit('updated', { source, records })
    return records
  } catch (error) {
    if (isCurrent(signal)) {
      cancelConfirmation()
      loadError.value = error.message || '提醒读取失败，请重试'
      emit('updated', { source, error })
    }
  }
}

useFamilyEvents(['reminder', 'sync'], (event) => {
  if (event.dayChanged && confirmation) {
    cancelConfirmation()
    message.warning('已到新的一天，请重新核对服药日期。')
  }
  if (event.type === 'sync' || event.elderId === Number(props.userId)) void refresh('live')
})

function reconcile() {
  if (!syncAfterWrite) return
  syncAfterWrite = false
  void refresh('live')
}

function verifyResponse(response, expectedId) {
  if (
    !response?.id ||
    Number(response.userId) !== Number(props.userId) ||
    (expectedId && response.id !== expectedId)
  )
    throw new Error('未能确认保存结果，正在重新读取。')
}

async function take(id) {
  if (operationBlocked.value) return
  const signal = scope.signal
  const item = reminders.value.find((r) => r.id === id)
  if (!item || isReminderTakenToday(item)) return
  const pending = beginConfirmation(item)
  try {
    await confirmDialog(
      reminderConfirmationText(props.elderName, item, props.elderMode ? '' : recorder),
      props.elderMode ? '确认服药记录' : `为${props.elderName}代记服药`,
      {
        signal: pending.controller.signal,
        confirmButtonText: props.elderMode ? '确认已服' : '已核实，确认代记'
      }
    )
  } catch {
    if (confirmation === pending) cancelConfirmation()
    return
  }
  if (!(await confirmCurrent(pending)) || !isCurrent(signal)) return
  try {
    const response = await takeReminder(
      id,
      {
        medicineName: item.medicineName,
        dosage: item.dosage || '',
        reminderTime: item.reminderTime
      },
      requestConfig
    )
    if (!isCurrent(signal)) return
    verifyResponse(response, id)
    reminders.value = reminders.value.map((row) => (row.id === id ? response : row))
    message.success(props.elderMode ? '已记录本次服药' : `已为${props.elderName}代记本次服药`)
    emit('reminder-updated', { id, action: 'taken', response })
  } catch (error) {
    if (!isCurrent(signal)) return
    message.error(error.message || '服药记录保存失败')
    syncAfterWrite = true
    emit('reminder-operation-failed', { id, action: 'taken', error })
  } finally {
    if (isCurrent(signal)) reconcile()
  }
}

async function remove(pending, signal) {
  if (!(await confirmCurrent(pending)) || !isCurrent(signal)) return
  const id = pending.item.id
  removingId.value = id
  try {
    const response = await removeReminder(id, requestConfig)
    if (!isCurrent(signal)) return
    reminders.value = reminders.value.filter((item) => item.id !== id)
    message.success('用药提醒已删除')
    emit('reminder-updated', { id, action: 'deleted', response })
  } catch (error) {
    if (!isCurrent(signal)) return
    message.error(error.message || '删除失败，请重试')
    syncAfterWrite = true
    emit('reminder-operation-failed', { id, action: 'deleted', error })
  } finally {
    if (isCurrent(signal)) {
      removingId.value = null
      reconcile()
    }
  }
}

function requestRemove(item) {
  if (operationBlocked.value) return
  const signal = scope.signal
  const pending = beginConfirmation(item)
  emit('reminder-delete-confirm-request', {
    item,
    userId: props.userId,
    signal: pending.controller.signal,
    confirm: () => remove(pending, signal),
    cancel: () => {
      if (confirmation === pending) cancelConfirmation()
    }
  })
}
const add = async () => {
  if (operationBlocked.value || editChanged.value || !addVisible.value) return
  errors.save = ''
  errors.name = form.medicineName.trim() ? '' : '请填写药品名称'
  errors.time = form.reminderTime ? '' : '请选择每天的提醒时间'
  if (errors.name || errors.time) {
    const input = errors.name ? nameInput : timeInput
    input.value?.focus()
    return
  }
  const signal = scope.signal
  const payload = {
    ...(editId.value
      ? {
          id: editId.value,
          expected: {
            medicineName: editOriginal.value.medicineName,
            dosage: editOriginal.value.dosage || '',
            reminderTime: editOriginal.value.reminderTime
          }
        }
      : {}),
    userId: Number(props.userId),
    medicineName: form.medicineName.trim(),
    reminderTime: form.reminderTime,
    dosage: form.dosage || ''
  }
  saving.value = true
  try {
    const response = await addReminder(payload, requestConfig)
    if (!isCurrent(signal)) return
    verifyResponse(response, editId.value)
    reminders.value = [...reminders.value.filter((r) => r.id !== response.id), response]
    addVisible.value = false
    editId.value = null
    editOriginal.value = null
    form.medicineName = ''
    form.reminderTime = '08:00'
    form.dosage = ''
    message.success('用药提醒已保存')
    emit('reminder-added', { payload, response })
    return { ok: true, response }
  } catch (error) {
    if (!isCurrent(signal)) return
    errors.save = error.message || '保存失败，请重试。已保留您填写的内容。'
    syncAfterWrite = true
    emit('reminder-operation-failed', { action: 'added', error })
    return { ok: false, error }
  } finally {
    if (isCurrent(signal)) {
      saving.value = false
      reconcile()
    }
  }
}

defineExpose({ refresh })
watch(
  () => props.userId,
  () => {
    // Abort closes only this object's pending confirmation; sent writes are not recalled.
    scope.abort()
    scope = new AbortController()
    scopeToken = localStorage.getItem('authToken')
    resetReminders()
    loadError.value = ''
    saving.value = false
    removingId.value = null
    cancelConfirmation()
    syncAfterWrite = false
    editId.value = null
    editOriginal.value = null
    addVisible.value = false
    Object.assign(form, { medicineName: '', reminderTime: '08:00', dosage: '' })
    emit('update:searchQuery', '')
    if (props.userId) void refresh('user-changed')
  },
  { immediate: true, flush: 'sync' }
)
onBeforeUnmount(() => {
  scope.abort()
  cancelConfirmation()
  resetReminders()
})
</script>

<style scoped>
.reminder-owner,
.taken-note,
.reminder-hint,
.form-error {
  overflow-wrap: anywhere;
  line-height: 1.55;
  font-size: 17px;
}
.reminder-owner {
  margin-bottom: 12px;
  color: var(--ds-text);
}
.reminder-owner p,
.reminder-hint {
  color: var(--ds-muted);
  margin: 6px 0 0;
}
.form-error {
  color: #a83e2c;
  margin: 6px 0 0;
  width: 100%;
}
.time-input[aria-invalid='true'],
.el-input:has(input[aria-invalid='true']) :deep(.el-input__wrapper) {
  outline: 2px solid #a83e2c;
}
.conflict {
  display: grid;
  gap: 10px;
  padding: 14px;
  margin-bottom: 14px;
  border-radius: 13px;
  font-size: 16px;
  background: #fff5e6;
  color: #724012;
}
.taken-note {
  padding: 12px;
  line-height: 1.65;
  margin: 0 0 12px;
  border-radius: 12px;
  background: #eef6ef;
  color: #275b46;
}
.elder-reminder-section {
  display: grid;
  align-content: start;
  gap: 14px;
  min-width: 0;
  height: 100%;
}
.elder-reminder-section header,
.elder-reminder-section__list li,
.elder-reminder-section__actions,
.elder-reminder-section__header-actions {
  display: flex;
  align-items: center;
}
.elder-reminder-section header,
.elder-reminder-section__list li {
  justify-content: space-between;
  gap: 12px;
}
.elder-reminder-section header p,
.elder-reminder-section header h2 {
  margin: 0;
}
.elder-reminder-section header p {
  color: var(--ds-accent);
  font-size: 16px;
  font-weight: 800;
}
.elder-reminder-section header h2 {
  margin-top: 2px;
  color: var(--ds-text);
  font-size: 24px;
}
.elder-reminder-section__header-actions,
.elder-reminder-section__actions {
  gap: 5px;
}
.elder-reminder-section__list {
  display: grid;
  align-content: start;
  list-style: none;
  margin: 0;
  padding: 0;
  border-top: 1px solid var(--ds-line);
}
.elder-reminder-section__list li {
  min-height: 58px;
  padding: 12px 0;
  border: 0;
  border-bottom: 1px solid var(--ds-line);
  border-radius: 0;
  background: transparent;
}
.elder-reminder-section__list li:last-child {
  border-bottom: 0;
}
.medicine strong,
.medicine span {
  display: block;
}
.medicine strong {
  color: var(--ds-text);
  font-size: 18px;
}
.medicine span {
  color: var(--ds-muted);
  font-size: 17px;
  margin-top: 3px;
}
.medicine time {
  color: var(--ds-accent);
  font-weight: 650;
  margin-right: 6px;
}
.elder-reminder-section > :deep(.el-empty) {
  min-height: 150px;
  padding: 12px 0;
}
.elder-reminder-section__empty-copy strong,
.elder-reminder-section__empty-copy p {
  display: block;
  margin: 0;
}
.elder-reminder-section__empty-copy strong {
  color: var(--ds-text);
  font-size: 17px;
}
.elder-reminder-section__empty-copy p {
  margin-top: 5px;
  color: var(--ds-muted);
  font-size: 17px;
}
.elder-reminder-section--compact-family {
  display: flex;
  flex-direction: column;
  height: 100%;
  gap: 12px;
}
.elder-reminder-section__summary {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  min-height: 58px;
  overflow: hidden;
  border: 1px solid var(--ds-line);
  border-radius: 10px;
  background: color-mix(in srgb, var(--ds-page-bg) 62%, var(--ds-surface));
}
.elder-reminder-section__summary > div {
  display: flex;
  flex-direction: column;
  justify-content: center;
  min-width: 0;
  padding: 8px 12px;
}
.elder-reminder-section__summary > div + div {
  border-left: 1px solid var(--ds-line);
}
.elder-reminder-section__summary span,
.elder-reminder-section__summary strong {
  display: block;
}
.elder-reminder-section__summary span {
  color: var(--ds-muted);
  font-size: 16px;
}
.elder-reminder-section__summary strong {
  margin-top: 2px;
  color: var(--ds-text);
  font-size: 17px;
}
.elder-reminder-section--compact-family .elder-reminder-section__list {
  flex: 1;
  min-height: 0;
  max-height: 460px;
  overflow-y: auto;
}
.elder-reminder-section--compact-family > :deep(.el-empty) {
  display: flex;
  flex: 1;
  align-items: center;
  justify-content: center;
  min-height: 128px;
}
.elder-reminder-section--compact-family
  .elder-reminder-section__actions
  :deep(.el-button--success) {
  font-weight: 600;
}
@media (max-width: 1000px) {
  .elder-reminder-section--compact-family {
    height: auto;
  }
  .elder-reminder-section--compact-family .elder-reminder-section__list {
    max-height: none;
    overflow: visible;
  }
}
@media (max-width: 640px) {
  .elder-reminder-section header {
    align-items: flex-start;
  }
  .elder-reminder-section__header-actions {
    align-items: flex-end;
    flex-direction: column;
  }
  .elder-reminder-section__list li {
    align-items: flex-start;
    flex-direction: column;
  }
}
.elder-reminder-section__list li,
.elder-reminder-section__actions {
  flex-wrap: wrap;
  overflow-wrap: anywhere;
}
.time-input {
  font-size: 18px;
  padding: 8px 14px;
  min-height: 46px;
  border: 1px solid #adc7ba;
  border-radius: 12px;
  width: 100%;
}
.elder-reminder-section__actions :deep(.el-button) {
  padding: 8px 12px;
  min-height: 44px;
  margin: 0;
}
.elder-reminder-section--mode .elder-reminder-section__summary span {
  font-size: 17px;
}
@media (max-width: 430px) {
  .elder-reminder-section__summary > div {
    align-items: center;
    padding-inline: 3px;
  }
}
</style>
