<template>
  <section class="family-board-card" aria-label="家庭留言板">
    <header class="board-heading">
      <h2>
        <el-icon aria-hidden="true"><i-ep-ChatDotRound /></el-icon>
        家庭留言板
      </h2>
      <button type="button" :disabled="loading || sending" @click="load()">
        {{ loading ? '刷新中…' : '刷新留言' }}
      </button>
    </header>
    <div class="family-board-body">
      <div
        ref="scrollRef"
        class="family-board-messages"
        role="log"
        aria-label="最近的家庭留言"
        tabindex="0"
      >
        <div v-if="error" class="board-empty" role="alert">
          <p>{{ error }}</p>
          <el-button :disabled="loading" @click="load()">重新加载</el-button>
        </div>
        <el-skeleton v-else-if="loading && !messages.length" :rows="2" animated />
        <div v-else-if="!messages.length" class="board-empty">
          <el-icon aria-hidden="true"><i-ep-ChatDotRound /></el-icon>
          <p>还没有留言，写下第一句问候吧。</p>
        </div>
        <article
          v-for="item in messages"
          :key="item.id"
          class="family-board-row"
          :class="{ mine: String(item.senderUserId) === me }"
        >
          <div class="message-bubble">
            <div class="message-meta">
              <strong>
                {{ String(item.senderUserId) === me ? '我' : item.senderName || '家人' }}
              </strong>
              <time :datetime="item.createdAt">{{ formatDate(item.createdAt) }}</time>
            </div>
            <p>{{ item.content }}</p>
          </div>
        </article>
      </div>
      <div class="family-board-input">
        <p>
          {{ elderName ? `${elderName}和已绑定家人可见。` : '已绑定的家人都可以看到留言。' }}
        </p>
        <el-input
          v-model="input"
          type="textarea"
          :rows="3"
          maxlength="500"
          show-word-limit
          placeholder="给家人说点什么…"
          aria-label="留言内容"
          :disabled="sending || !elderId"
          @input="sendError = ''"
        />
        <p v-if="sendError" role="alert" class="field-issue">{{ sendError }}</p>
        <el-button
          type="primary"
          :loading="sending"
          :disabled="!input.trim() || !elderId || !!error || loading"
          @click="send"
        >
          <el-icon aria-hidden="true"><i-ep-Position /></el-icon>
          发送留言
        </el-button>
      </div>
    </div>
  </section>
</template>

<script setup>
import { ref, computed, watch, onBeforeUnmount, nextTick, reactive } from 'vue'
import { createFamilyMessage, getFamilyMessages } from '@/api/family'
import { useFamilyEvents } from '@/composables/useFamilyEvents'
import { message } from '@/utils/feedback'
import { formatDate } from './presentation'

const props = defineProps({
  elderId: { type: [Number, String], required: true },
  elderName: { type: String, default: '' }
})
const me = localStorage.getItem('userId')
const session = localStorage.getItem('authToken')
const options = { skipLoading: true, skipErrorMessage: true }
const messages = ref([])
const loading = ref(false)
const error = ref('')
const sendError = ref('')
const scrollRef = ref(null)
// 草稿只驻留在本页内存中。切换家人后保留各自的输入，退出页面时清除。
const drafts = reactive(new Map())
const pending = reactive(new Set())
const input = computed({
  get: () => drafts.get(props.elderId) || '',
  set: (value) => drafts.set(props.elderId, value)
})
const sending = computed(() => pending.has(props.elderId))
let version = 0
let disposed = false
let refreshTimer
const current = () => !disposed && session === localStorage.getItem('authToken')

function scheduleRead() {
  clearTimeout(refreshTimer)
  refreshTimer = setTimeout(() => {
    if (!sending.value) void load(true)
  }, 80)
}

async function load(background = false) {
  clearTimeout(refreshTimer)
  const id = props.elderId
  if (!id || !current()) return
  const request = ++version
  if (!background) loading.value = true
  try {
    const data = await getFamilyMessages(id, options)
    if (!current() || request !== version || id !== props.elderId) return
    if (
      !Array.isArray(data) ||
      data.some((item) => !item.id || Number(item.elderId) !== Number(id))
    )
      throw new Error('家庭留言信息不完整')
    const box = scrollRef.value
    const stick = !background || !box || box.scrollHeight - box.clientHeight - box.scrollTop < 36
    error.value = ''
    messages.value = data
    await nextTick()
    const area = scrollRef.value
    if (area && stick && request === version) area.scrollTop = area.scrollHeight
  } catch {
    if (!current() || request !== version || id !== props.elderId) return
    messages.value = []
    error.value = '暂时无法读取留言，请重新加载。'
  } finally {
    if (request === version) loading.value = false
  }
}

async function send() {
  const id = props.elderId
  const content = input.value.trim()
  if (!id || !content || sending.value || error.value || loading.value || !current()) return
  pending.add(id)
  sendError.value = ''
  clearTimeout(refreshTimer)
  version++
  try {
    const row = await createFamilyMessage({ elderId: Number(id), content }, options)
    if (!current()) return
    if (!row?.id || Number(row.elderId) !== Number(id) || String(row.senderUserId) !== me)
      throw new Error('未能确认发送结果，请先核对最新留言。')
    drafts.delete(id)
    if (id === props.elderId) {
      messages.value = [...messages.value.filter((item) => item.id !== row.id), row].slice(-50)
      message.success('留言已发送')
      await nextTick()
      const box = scrollRef.value
      if (box && id === props.elderId) box.scrollTop = box.scrollHeight
    }
  } catch {
    if (current() && id === props.elderId)
      sendError.value = '暂时无法确认是否发出。草稿已保留，请先刷新留言再决定是否重发。'
  } finally {
    pending.delete(id)
    if (current() && id === props.elderId) scheduleRead()
  }
}

useFamilyEvents(['message', 'sync', 'binding'], ({ type, elderId, action }) => {
  if (!current()) return
  if (type === 'binding') {
    if (action === 'unbound' && Number(me) !== elderId) drafts.delete(elderId)
    return
  }
  if ((type === 'sync' || elderId === Number(props.elderId)) && !sending.value) scheduleRead()
})

watch(
  () => props.elderId,
  () => {
    clearTimeout(refreshTimer)
    version++
    loading.value = false
    error.value = ''
    sendError.value = ''
    messages.value = []
    void load()
  },
  { immediate: true, flush: 'sync' }
)

onBeforeUnmount(() => {
  disposed = true
  clearTimeout(refreshTimer)
  version++
})
</script>

<style scoped>
.family-board-card {
  min-width: 0;
  padding: clamp(18px, 2.1vw, 28px);
  color: var(--ds-text);
  background: var(--ds-surface);
  border: 1px solid var(--ds-line);
  border-radius: 20px;
  box-shadow: 0 5px 20px rgb(31 69 49 / 4%);
}
.board-heading,
.board-heading h2 {
  display: flex;
  align-items: center;
  gap: 10px;
}
.board-heading {
  justify-content: space-between;
  flex-wrap: wrap;
  margin-bottom: 16px;
}
.board-heading h2 {
  margin: 0;
  font-size: clamp(20px, 2vw, 23px);
  font-weight: 750;
}
.board-heading .el-icon {
  color: var(--ds-accent);
}
.board-heading button {
  min-height: 44px;
  font-size: 16px;
  color: var(--ds-accent-hover);
  font-weight: 700;
  cursor: pointer;
  background: none;
}
.family-board-body {
  display: grid;
  grid-template-columns: minmax(0, 1.4fr) minmax(0, 1fr);
  align-items: stretch;
  gap: 24px;
}
.family-board-card .family-board-body .family-board-messages {
  min-width: 0;
  overflow: auto;
  max-height: 310px;
  margin: 0;
  padding: 0 20px 0 0;
  border-right: 1px solid var(--ds-line);
}
.family-board-card .family-board-messages .family-board-row {
  display: flex;
  margin: 0;
}
.family-board-card .family-board-row + .family-board-row {
  margin-top: 12px;
}
.family-board-row.mine {
  justify-content: flex-end;
}
.message-bubble {
  max-width: 92%;
  padding: 12px 16px;
  border-radius: 6px 16px 16px;
  background: #f4f5f1;
}
.mine .message-bubble {
  background: #e6f4eb;
  border-radius: 16px 6px 16px 16px;
}
.message-meta {
  display: flex;
  gap: 4px 15px;
  flex-wrap: wrap;
  align-items: baseline;
  color: var(--ds-muted);
  font-size: 16px;
}
.message-meta strong {
  overflow-wrap: anywhere;
  color: var(--ds-accent-hover);
}
.message-bubble p {
  margin: 4px 0 0;
  overflow-wrap: anywhere;
  white-space: pre-wrap;
  line-height: 1.65;
  font-size: 17px;
}
.family-board-card .family-board-input {
  display: grid;
  align-content: start;
  gap: 12px;
  min-width: 0;
}
.family-board-input p {
  margin: 0;
  font-size: 16px;
  color: var(--ds-muted);
  overflow-wrap: anywhere;
}
.family-board-input :deep(.el-textarea__inner) {
  padding: 12px 14px 24px;
  font-size: 17px;
  resize: vertical;
  max-height: 290px;
}
.family-board-input .el-button {
  justify-self: end;
  min-height: 46px;
  gap: 6px;
  font-size: 17px;
}
.board-empty {
  display: grid;
  min-height: 174px;
  justify-items: center;
  align-content: center;
  text-align: center;
  gap: 10px;
  font-size: 16px;
  color: var(--ds-muted);
}
.board-empty .el-icon {
  font-size: 32px;
  color: var(--ds-accent);
}
@media (max-width: 780px) {
  .family-board-body {
    grid-template-columns: minmax(0, 1fr);
    gap: 16px;
  }
  .family-board-card .family-board-body .family-board-messages {
    border-right: 0;
    padding: 0 0 16px;
    border-bottom: 1px solid var(--ds-line);
  }
  .family-board-input .el-button {
    justify-self: stretch;
  }
  .board-empty {
    min-height: 98px;
  }
}
</style>
