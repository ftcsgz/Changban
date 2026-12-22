<template>
  <section
    class="elder-safety-section"
    :class="{ 'elder-safety-section--mode': elderMode }"
    aria-labelledby="elder-safety-title"
  >
    <header class="elder-safety-section__header">
      <div>
        <p class="elder-safety-section__eyebrow">家庭联络</p>
        <h2 id="elder-safety-title">平安与求助</h2>
      </div>
      <span class="elder-safety-section__status" :class="{ 'is-safe': hasCheckedInToday }">
        {{
          checkError
            ? '读取失败'
            : checkPending
              ? '读取中…'
              : hasCheckedInToday
                ? '今日已报平安'
                : '今日尚未报平安'
        }}
      </span>
    </header>

    <div class="elder-safety-section__grid">
      <article class="elder-safety-section__action">
        <h3>报平安</h3>
        <p>
          {{ checkinTime ? `最近报平安：${formatTime(checkinTime)}` : '记录今天的平安' }}
          <span class="sharing">{{ visibilityNote }}</span>
        </p>
        <el-button
          type="success"
          :plain="hasCheckedInToday"
          :class="{ 'checkin-saved': hasCheckedInToday }"
          :loading="checkinLoading"
          :disabled="busy || hasCheckedInToday || checkPending"
          @click="send('checkin', submitCheckin)"
        >
          {{ hasCheckedInToday ? '✓ 今日已报平安' : '立即报平安' }}
        </el-button>
      </article>

      <article class="elder-safety-section__action elder-safety-section__action--help">
        <h3>站内求助</h3>
        <p>
          {{
            bound === false ? '尚未绑定家人，求助无法送达。' : '已绑定的家人在线时可看到提示。'
          }}紧急时请直接打电话。
        </p>
        <el-button
          type="danger"
          plain
          :disabled="busy"
          :loading="emergencyLoading"
          @click="send('help', submitHelp)"
        >
          发起求助
        </el-button>
      </article>
    </div>

    <div class="elder-safety-section__details">
      <article id="progress" tabindex="-1" class="elder-safety-section__detail">
        <div class="elder-safety-section__card-title">
          <h3>求助进度</h3>
          <div class="elder-safety-section__title-actions">
            <el-button text type="primary" @click="refreshHelpLogs()">刷新</el-button>
            <el-button
              v-if="helpLogEntries.length"
              text
              type="primary"
              @click="allHelpLogsVisible = true"
            >
              查看全部 →
            </el-button>
          </div>
        </div>
        <p v-if="helpFailed" role="alert">求助记录读取失败，请刷新。</p>
        <p v-else-if="helpLogEntriesLoading">正在读取…</p>
        <el-empty v-else-if="!helpLogEntries.length" description="暂无求助记录" :image-size="60" />
        <ul v-else class="elder-safety-section__list">
          <li v-for="item in recentHelpLogEntries" :key="item.id || item.createTime">
            <span>{{ formatTime(item.createTime) || '时间未知' }}</span>
            <span
              class="elder-safety-section__log-status"
              :class="{ 'is-done': item.status === 'DONE' }"
            >
              {{ helpStatus(item) }}
            </span>
            <HelpProgress :log="item" />
          </li>
        </ul>
      </article>

      <article
        id="contacts"
        tabindex="-1"
        class="elder-safety-section__detail"
        :class="{ 'contacts-first': $route.hash === '#contacts' }"
      >
        <div class="elder-safety-section__card-title">
          <h3>紧急联系人</h3>
          <el-button text type="primary" :disabled="contactSaving" @click="toggleContactForm">
            {{ contactFormVisible ? '取消填写' : '新增联系人' }}
          </el-button>
        </div>
        <el-form
          v-if="contactFormVisible"
          label-position="top"
          class="elder-safety-section__contact-form"
        >
          <el-form-item label="姓名（必填）">
            <el-input
              v-model="contactForm.displayName"
              maxlength="64"
              :disabled="contactSaving"
              @input="issues.name = ''"
            />
            <p v-if="issues.name" role="alert" class="field-issue">{{ issues.name }}</p>
          </el-form-item>
          <el-form-item label="联系电话（11 位手机号）">
            <el-input
              v-model="contactForm.phone"
              inputmode="tel"
              :disabled="contactSaving"
              @input="issues.phone = ''"
            />
            <p v-if="issues.phone" role="alert" class="field-issue">{{ issues.phone }}</p>
          </el-form-item>
          <el-form-item label="联系顺序（1 最先）">
            <el-input-number
              v-model="contactForm.priorityOrder"
              :min="1"
              :max="20"
              :disabled="contactSaving"
              @update:model-value="issues.priority = ''"
            />
            <p v-if="issues.priority" role="alert" class="field-issue">{{ issues.priority }}</p>
          </el-form-item>
          <el-form-item label="关系">
            <el-select v-model="contactForm.contactType" :disabled="contactSaving">
              <el-option label="家人" value="FAMILY" />
              <el-option label="其他" value="OTHER" />
            </el-select>
          </el-form-item>
          <p v-if="contactFormError" class="field-issue" role="alert">{{ contactFormError }}</p>
          <el-button
            type="primary"
            :loading="contactSaving"
            :disabled="contactsLoading || !!contactsError || pendingContactId != null"
            @click="requestCreateContact"
          >
            {{ editingId ? '保存修改' : '保存联系人' }}
          </el-button>
        </el-form>

        <p v-if="contactsLoading" role="status">正在加载紧急联系人…</p>
        <div v-else-if="contactsError" role="alert">
          <p>{{ contactsError }}</p>
          <el-button @click="loadContacts">重新加载联系人</el-button>
        </div>
        <el-empty v-else-if="!emergencyContacts.length" :image-size="52">
          <template #description>
            <div class="elder-safety-section__empty-copy">
              <strong>暂无紧急联系人</strong>
              <p>点「新增联系人」保存号码。以后点号码就能拨打电话。</p>
            </div>
          </template>
        </el-empty>
        <ul v-else class="elder-safety-section__list">
          <li v-for="contact in emergencyContacts" :key="contact.id || contact.phone">
            <div class="contact-link">
              <strong>{{ contact.displayName }}</strong>
              <a :href="'tel:' + contact.phone">
                <el-icon><i-ep-Phone /></el-icon>
                {{ contact.phone }}
              </a>
            </div>
            <el-button
              text
              type="primary"
              :disabled="pendingContactId != null || contactSaving"
              @click="startEdit(contact)"
            >
              编辑
            </el-button>
            <el-button
              text
              type="danger"
              :loading="contactDeletingId === contact.id"
              :disabled="pendingContactId != null || contactSaving"
              @click="requestDeleteContact(contact)"
            >
              删除
            </el-button>
          </li>
        </ul>
      </article>
    </div>

    <el-dialog v-model="allHelpLogsVisible" title="全部求助记录" width="min(92vw, 640px)">
      <el-empty v-if="!helpLogEntries.length" description="暂无求助记录" :image-size="60" />
      <div v-else class="elder-safety-section__history-scroll">
        <ul class="elder-safety-section__list elder-safety-section__list--history">
          <li v-for="item in helpLogEntries" :key="item.id || item.createTime">
            <span>{{ formatTime(item.createTime) || '时间未知' }}</span>
            <span
              class="elder-safety-section__log-status"
              :class="{ 'is-done': item.status === 'DONE' }"
            >
              {{ helpStatus(item) }}
            </span>
            <HelpProgress :log="item" />
          </li>
        </ul>
      </div>
      <template #footer><el-button @click="allHelpLogsVisible = false">关闭</el-button></template>
    </el-dialog>
  </section>
</template>

<script setup>
import { nextTick, computed, onMounted, onBeforeUnmount, reactive, ref, watch } from 'vue'
import { useFamilyEvents } from '@/composables/useFamilyEvents'
import { useSafetyActions } from '@/composables/useSafetyActions'
import { useSafety } from '@/composables/useSafety'
import { useSectionFocus } from '@/composables/useSectionFocus'
import { getMyFamily } from '@/api/family'
import HelpProgress from '@/components/family/HelpProgress.vue'
import { confirmDialog, message } from '@/utils/feedback'

const props = defineProps({
  userId: {
    type: [Number, String],
    required: true
  },
  elderMode: {
    type: Boolean,
    default: false
  }
})

const emit = defineEmits([
  'checkin-success',
  'checkin-failed',
  'help-created',
  'help-failed',
  'refreshed',
  'updated'
])

const {
  hasCheckedInToday,
  checkinTime,
  checkinLoading,
  emergencyLoading,
  helpLogEntries,
  helpLogsLoading: helpLogEntriesLoading,
  loadCheckinStatus,
  checkin,
  loadHelpLogs,
  createHelp,
  emergencyContacts,
  contactsLoading,
  contactsError,
  contactSaving,
  contactDeletingId,
  resetContacts,
  loadContacts,
  addContact,
  removeContact
} = useSafety()

const { busy, send } = useSafetyActions()
const bound = ref(null)
const visibilityNote = computed(() =>
  bound.value === null
    ? '仅已绑定的家人可查看'
    : bound.value
      ? '已绑定的家人可查看'
      : '尚未绑定家人，仅自己可见'
)
let familyRequest = 0
async function readFamily() {
  const version = ++familyRequest
  try {
    const people = await getMyFamily(background)
    if (version === familyRequest) bound.value = people.length > 0
  } catch {
    if (version === familyRequest) bound.value = null
  }
}
const issues = reactive({ name: '', phone: '', priority: '' })
const editingId = ref(null),
  checkPending = ref(true),
  checkError = ref(false),
  helpFailed = ref(false)
function startEdit(c) {
  resetContactForm()
  editingId.value = c.id
  contactFormError.value = ''
  for (const k of Object.keys(contactForm)) contactForm[k] = c[k]
  contactFormVisible.value = true
  nextTick(() => document.querySelector('.elder-safety-section__contact-form input')?.focus())
}
const contactFormVisible = ref(false)
const contactFormError = ref('')
const pendingContactId = ref(null)
let contactScope = new AbortController()
const allHelpLogsVisible = ref(false)
const contactForm = reactive({
  priorityOrder: 1,
  displayName: '',
  phone: '',
  contactType: 'FAMILY'
})
const recentHelpLogEntries = computed(() => {
  const pending = helpLogEntries.value.filter((log) => log.status === 'pending')
  const done = helpLogEntries.value.filter((log) => log.status === 'DONE')
  return [...pending, ...done.slice(0, Math.max(0, 5 - pending.length))]
})

function helpStatus(log) {
  if (log.status === 'DONE') return '已处理完成'
  if (bound.value === false) return '尚未绑定家人，暂时无人接手'
  if (log.contactedAt) return '已联系，处理中'
  return log.claimedBy ? '家人已接手' : '待处理，等待家人接手'
}

function formatTime(value) {
  if (!value) return ''
  const date = new Date(value)
  return Number.isNaN(date.getTime())
    ? ''
    : date.toLocaleString('zh-CN', {
        month: 'long',
        day: 'numeric',
        hour: '2-digit',
        minute: '2-digit',
        hour12: false
      })
}

const background = { skipLoading: true, skipErrorMessage: true }
let helpRequest = 0
const refreshHelpLogs = async (silent = false) => {
  const current = ++helpRequest
  try {
    helpFailed.value = false
    const records = await loadHelpLogs(props.userId, silent === true ? background : undefined)
    if (current !== helpRequest) return []
    emit('updated', { type: 'help-logs', records })
    return records
  } catch (error) {
    if (current !== helpRequest) return []
    helpFailed.value = true
    emit('updated', { type: 'help-logs', error })
    return []
  }
}

const submitCheckin = async () => {
  try {
    const response = await checkin()
    checkError.value = false
    hasCheckedInToday.value = true
    checkinTime.value = null
    try {
      await loadCheckinStatus({ skipErrorMessage: true })
    } catch {
      message.warning('已保存报平安，暂时无法读取记录时间，请稍后刷新。')
    }
    emit('checkin-success', response)
    emit('updated', { type: 'checkin', response })
    return response
  } catch (error) {
    emit('checkin-failed', error)
    throw error
  }
}

const submitHelp = async () => {
  try {
    const response = await createHelp({})
    await refreshHelpLogs()
    emit('help-created', response)
    emit('updated', { type: 'help-created', response })
    return response
  } catch (error) {
    emit('help-failed', error)
    throw error
  }
}

const refreshSafety = async (source = 'manual') => {
  try {
    const [checkinStatus, helpLogs] = await Promise.all([loadCheckinStatus(), refreshHelpLogs()])
    const result = { checkinStatus, helpLogs }
    emit('refreshed', { source, ...result })
    return result
  } catch (error) {
    checkError.value = true
    emit('refreshed', { source, error })
  } finally {
    checkPending.value = false
  }
}

useFamilyEvents(['sync', 'binding'], readFamily)
useFamilyEvents(['sync', 'help', 'checkin'], async (event) => {
  if (event.elderId && event.elderId !== Number(props.userId)) return
  if (event.type !== 'checkin') void refreshHelpLogs(true)
  if (event.type !== 'help') {
    try {
      await loadCheckinStatus(background)
      checkError.value = false
    } catch {
      checkError.value = true
    }
  }
})

async function requestCreateContact() {
  if (
    contactSaving.value ||
    pendingContactId.value != null ||
    contactsLoading.value ||
    contactsError.value
  )
    return
  contactFormError.value = ''
  issues.name = contactForm.displayName.trim() ? '' : '请填写联系人姓名。'
  issues.phone = /^\d{11}$/.test(contactForm.phone.trim()) ? '' : '请输入 11 位手机号码。'
  issues.priority =
    !Number.isInteger(contactForm.priorityOrder) ||
    contactForm.priorityOrder < 1 ||
    contactForm.priorityOrder > 20
      ? '请填写 1 到 20 之间的整数。'
      : ''
  if (Object.values(issues).some(Boolean)) return
  const signal = contactScope.signal
  try {
    const saved = await addContact(
      {
        priorityOrder: contactForm.priorityOrder,
        displayName: contactForm.displayName.trim(),
        phone: contactForm.phone.trim(),
        contactType: contactForm.contactType
      },
      editingId.value
    )
    if (!saved || signal.aborted) return
    resetContactForm()
    contactFormVisible.value = false
    message.success('联系人已保存')
  } catch (error) {
    if (!signal.aborted) contactFormError.value = error.message || '保存失败，请重试'
  }
}

async function requestDeleteContact(contact) {
  if (pendingContactId.value != null || contactSaving.value) return
  const signal = contactScope.signal
  pendingContactId.value = contact.id
  try {
    await confirmDialog(
      `确定删除紧急联系人“${contact.displayName}”（${contact.phone}）吗？`,
      '删除紧急联系人',
      { signal, confirmButtonText: '确认删除' }
    )
    if (signal.aborted) return
    if (await removeContact(contact.id)) message.success('联系人已删除')
  } catch (error) {
    if (error !== 'cancel' && !signal.aborted) message.error(error.message || '删除失败，请重试')
  } finally {
    if (!signal.aborted) pendingContactId.value = null
  }
}

function toggleContactForm() {
  resetContactForm()
  contactFormVisible.value = !contactFormVisible.value
}
function resetContactForm() {
  Object.assign(issues, { name: '', phone: '', priority: '' })
  editingId.value = null
  Object.assign(contactForm, {
    priorityOrder: 1,
    displayName: '',
    phone: '',
    contactType: 'FAMILY'
  })
  contactFormError.value = ''
}

// This component alone owns contact loading and mutations through useSafety.
watch(
  () => props.userId,
  () => {
    contactScope.abort()
    contactScope = new AbortController()
    resetContacts()
    resetContactForm()
    pendingContactId.value = null
    contactFormVisible.value = false
    if (props.userId) void loadContacts()
  },
  { immediate: true, flush: 'sync' }
)
onBeforeUnmount(() => {
  contactScope.abort()
  resetContacts()
})

onMounted(() => {
  readFamily()
  refreshSafety('mounted').catch(() => {})
})
useSectionFocus(
  ['progress', 'contacts'],
  () => !checkPending.value && !contactsLoading.value && !helpLogEntriesLoading.value
)
</script>

<style scoped>
.elder-safety-section {
  display: grid;
  gap: 20px;
  min-width: 0;
}
.elder-safety-section__header,
.elder-safety-section__card-title,
.elder-safety-section__grid,
.elder-safety-section__title-actions {
  display: flex;
  gap: 14px;
}
.elder-safety-section__header,
.elder-safety-section__card-title {
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
}
.sharing {
  display: block;
}
.elder-safety-section__title-actions {
  align-items: center;
  gap: 2px;
}
.elder-safety-section__header h2,
.elder-safety-section__header p,
.elder-safety-section__action h3,
.elder-safety-section__action p,
.elder-safety-section__detail h3 {
  margin: 0;
}
.elder-safety-section__eyebrow {
  color: var(--ds-accent);
  font-size: 17px;
  font-weight: 800;
}
.elder-safety-section__header h2 {
  margin-top: 3px;
  color: var(--ds-text);
  font-size: 27px;
}
.elder-safety-section__status {
  border-radius: 999px;
  background: #fff7ed;
  color: #a04a24;
  padding: 7px 11px;
  font-size: 16px;
  font-weight: 800;
}
.elder-safety-section__status.is-safe {
  background: #ecf8f0;
  color: var(--ds-accent-hover);
}
.elder-safety-section__grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  overflow: hidden;
  gap: 0;
  border: 1px solid var(--ds-line);
  border-radius: 14px;
  background: var(--ds-surface);
}
.elder-safety-section__action {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  align-items: center;
  gap: 5px 18px;
  min-width: 0;
  padding: 19px 21px;
}
.elder-safety-section__action + .elder-safety-section__action {
  border-left: 1px solid var(--ds-line);
}
.elder-safety-section__action h3 {
  color: var(--ds-text);
  font-size: 20px;
}
.elder-safety-section__action p {
  color: var(--ds-muted);
  font-size: 16px;
  line-height: 1.5;
}
.elder-safety-section__action .el-button {
  grid-column: 2;
  grid-row: 1 / 3;
  min-width: 126px;
}
.elder-safety-section__action .checkin-saved.is-disabled {
  color: #226448;
  background: #ecf8f0;
  border-color: #bee1ce;
  opacity: 1;
}
.elder-safety-section__action--help {
  background: color-mix(in srgb, var(--el-color-danger) 3%, var(--ds-surface));
}
.elder-safety-section__details {
  display: grid;
  grid-template-columns: minmax(0, 7fr) minmax(0, 5fr);
  align-items: start;
  gap: 0;
}
.elder-safety-section__detail {
  min-width: 0;
  padding: 17px 22px;
  border-top: 1px solid var(--ds-line);
  border-bottom: 1px solid var(--ds-line);
}
.elder-safety-section__detail + .elder-safety-section__detail {
  border-left: 1px solid var(--ds-line);
}
.elder-safety-section__detail h3 {
  color: var(--ds-text);
  font-size: 20px;
}
.elder-safety-section__list {
  display: grid;
  list-style: none;
  margin: 13px 0 0;
  padding: 0;
  border-top: 1px solid var(--ds-line);
}
.elder-safety-section__list li {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  min-height: 48px;
  padding: 9px 0;
  border-bottom: 1px solid var(--ds-line);
}
.elder-safety-section__list li:last-child {
  border-bottom: 0;
}
.elder-safety-section__log-status {
  color: #a04a24;
  font-size: 16px;
  font-weight: 800;
}
.elder-safety-section__log-status.is-done {
  color: var(--ds-accent-hover);
}
.elder-safety-section__detail :deep(.el-empty) {
  min-height: 180px;
  padding: 10px 0;
}
.elder-safety-section__empty-copy strong,
.elder-safety-section__empty-copy p {
  display: block;
  margin: 0;
}
.elder-safety-section__empty-copy strong {
  color: var(--ds-text);
  font-size: 17px;
}
.elder-safety-section__empty-copy p {
  margin-top: 5px;
  color: var(--ds-muted);
  font-size: 16px;
}
.elder-safety-section__contact-form {
  margin-top: 12px;
}
.elder-safety-section__history-scroll {
  max-height: min(55vh, 480px);
  overflow-y: auto;
  padding-right: 6px;
}
.elder-safety-section__list--history {
  margin-top: 0;
}
@media (max-width: 860px) {
  .contacts-first {
    order: -1;
  }
  .elder-safety-section__details {
    grid-template-columns: 1fr;
  }
  .elder-safety-section__detail + .elder-safety-section__detail {
    border-top: 1px solid var(--ds-line);
    border-left: 0;
  }
}
@media (max-width: 640px) {
  .elder-safety-section__grid {
    grid-template-columns: 1fr;
  }
  .elder-safety-section__action {
    grid-template-columns: 1fr;
  }
  .elder-safety-section__action + .elder-safety-section__action {
    border-top: 1px solid var(--ds-line);
    border-left: 0;
  }
  .elder-safety-section__action .el-button {
    grid-column: 1;
    grid-row: auto;
    justify-self: start;
  }
  .elder-safety-section__header {
    align-items: flex-start;
    flex-direction: column;
  }
}
.contact-link {
  display: grid;
  gap: 3px;
  flex: 1 0 155px;
  overflow-wrap: anywhere;
}
.contact-link a {
  display: flex;
  white-space: nowrap;
  font-variant-numeric: tabular-nums;
  align-items: center;
  min-height: 44px;
  color: var(--ds-accent);
  gap: 4px;
}
.elder-safety-section__list li {
  flex-wrap: wrap;
}
.elder-safety-section__contact-form {
  scroll-margin-top: 100px;
}
@media (max-width: 470px) {
  .elder-safety-section__detail {
    padding: 16px 10px;
  }
  .elder-safety-section__card-title {
    gap: 4px;
  }
  .elder-safety-section__title-actions :deep(.el-button) {
    padding-inline: 6px;
  }
  #contacts .contact-link {
    flex-basis: 100%;
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    justify-content: space-between;
  }
  #contacts li {
    justify-content: flex-end;
    gap: 0 8px;
  }
}
</style>
