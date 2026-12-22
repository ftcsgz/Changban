<template>
  <section class="inbox-page" aria-labelledby="inbox-title">
    <header>
      <div>
        <h1 id="inbox-title">消息中心</h1>
        <p v-if="!error" role="status">
          {{ unreadCount == null ? '正在核对未读消息' : '共有 ' + unreadCount + ' 条未读消息' }}
        </p>
      </div>
      <button type="button" :disabled="busy || loading || !!error || !unreadCount" @click="markAll">
        全部标为已读
      </button>
    </header>
    <p class="intro">
      {{
        elder
          ? '已读只表示您看过消息。想知道谁接手了您的求助，请点「查看进度」。'
          : '已读只表示看过消息。收到求助后，请点「查看进度」，确认谁在跟进。'
      }}
    </p>
    <div class="filters">
      <div class="switch" role="group" aria-label="阅读状态">
        <button type="button" :aria-pressed="!unread" @click="unread = false">全部</button>
        <button type="button" :aria-pressed="unread" @click="unread = true">未读</button>
      </div>
      <select v-model="category" aria-label="消息类型">
        <option value="">全部类型</option>
        <option v-for="(name, type) in categories" :key="type" :value="type">{{ name }}</option>
      </select>
      <select v-if="!elder && members.length" v-model="elderId" aria-label="按家人筛选">
        <option value="">全部家人</option>
        <option v-for="m in members" :key="m.id" :value="m.id">{{ m.name || '家人' }}</option>
      </select>
      <button
        v-if="!error || items.length"
        type="button"
        :disabled="busy || loading"
        @click="load()"
      >
        刷新
      </button>
    </div>
    <p v-if="membersError" class="error" role="alert">
      暂时无法按家人筛选，当前显示所有家人的消息。
      <button type="button" @click="loadMembers">重新获取家人列表</button>
    </p>
    <p v-if="error" class="error" role="alert">
      {{ error }}
      <button v-if="!items.length" type="button" :disabled="busy || loading" @click="load()">
        重新加载
      </button>
    </p>
    <p v-else-if="!items.length" class="empty" role="status">
      {{ loading ? '正在读取消息…' : unread ? '暂无未读消息' : '暂无消息' }}
    </p>
    <ol v-if="items.length" aria-label="消息列表" :aria-busy="loading">
      <li
        v-for="item in items"
        :key="item.id"
        :class="{ fresh: !item.readAt }"
        :data-category="item.category"
      >
        <div class="meta">
          <strong :class="{ danger: item.category === 'help' }">
            {{ categories[item.category] }}
          </strong>
          <span v-if="!elder && item.elderId">{{ item.elderName || '家人' }}</span>
          <time :datetime="item.createdAt">{{ formatDate(item.createdAt) }}</time>
          <span class="state">{{ item.readAt ? '已读' : '未读' }}</span>
        </div>
        <div class="row">
          <h2>{{ inboxLabel(item) }}</h2>
          <div class="actions">
            <button v-if="!item.readAt" type="button" :disabled="busy" @click="mark(item)">
              标为已读
            </button>
            <button type="button" class="go" :disabled="busy" @click="mark(item, true)">
              {{ inboxAction(item) }}
            </button>
          </div>
        </div>
      </li>
    </ol>
    <button
      v-if="cursor"
      type="button"
      class="more"
      :disabled="loading || busy"
      @click="load(true)"
    >
      {{ loading ? '正在读取…' : '加载更早的消息' }}
    </button>
  </section>
</template>

<script setup>
import { onMounted, onScopeDispose, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { getFamilyElders } from '@/api/family'
import { listInbox, readInbox, readAllInbox, inboxEvents } from '@/api/inbox'
import { useFamilyEvents } from '@/composables/useFamilyEvents'
import { categories, inboxLabel, inboxTarget, inboxAction } from '@/utils/inbox'
import { formatDate } from '@/components/family/presentation'
import { confirmDialog, message } from '@/utils/feedback'

const elder = localStorage.getItem('userRole') === 'ROLE_ELDER'
const token = localStorage.getItem('authToken')
const router = useRouter()
const members = ref([]),
  membersError = ref(false),
  items = ref([]),
  loading = ref(true),
  busy = ref(false)
const category = ref(''),
  elderId = ref(''),
  unread = ref(false),
  error = ref('')
const cursor = ref(null),
  newest = ref(null),
  unreadCount = ref(null)
let version = 0,
  familyVersion = 0
const scope = new AbortController()
const current = () => !scope.signal.aborted && token === localStorage.getItem('authToken')

async function load(more = false) {
  if (!current()) return
  const n = ++version
  loading.value = true
  error.value = ''
  try {
    const result = await listInbox({
      unread: unread.value,
      category: category.value || undefined,
      elderId: elderId.value || undefined,
      beforeId: more ? cursor.value : undefined
    })
    if (!current() || n !== version) return
    if (
      !Array.isArray(result?.items) ||
      !Number.isSafeInteger(result.unreadCount) ||
      result.unreadCount < 0
    )
      throw new Error()
    items.value = more ? [...items.value, ...result.items] : result.items
    cursor.value = result.nextBeforeId
    newest.value = result.newestId
    unreadCount.value = result.unreadCount
  } catch {
    if (current() && n === version)
      error.value = more
        ? '未能加载更早的消息，请再试一次。'
        : items.value.length
          ? '暂时无法更新消息，请点「刷新」重试。'
          : '暂时读不到消息。'
  } finally {
    if (current() && n === version) loading.value = false
  }
}
async function loadMembers() {
  if (elder || !current()) return
  const n = ++familyVersion
  try {
    const data = await getFamilyElders({ skipLoading: true, skipErrorMessage: true })
    if (!current() || n !== familyVersion) return
    if (!Array.isArray(data)) throw new Error()
    membersError.value = false
    members.value = data
    if (elderId.value && !data.some((m) => m.id === elderId.value)) elderId.value = ''
  } catch {
    if (current() && n === familyVersion) {
      members.value = []
      elderId.value = ''
      membersError.value = true
    }
  }
}
async function write(op, target) {
  if (busy.value || !current()) return
  busy.value = true
  try {
    await op()
    if (!current()) return
    window.dispatchEvent(new Event('changban:inbox-read'))
    if (target) {
      if (!elder && target.elderId)
        localStorage.setItem('familySelectedElderId', String(target.elderId))
      await router.push(inboxTarget(target, elder))
    } else await load()
  } catch (err) {
    if (current() && err !== 'cancel') {
      message.error(err?.message || '消息状态更新失败，请重试。')
      await load()
    }
  } finally {
    busy.value = false
  }
}
function mark(item, open = false) {
  return write(() => readInbox(item.id), open ? item : null)
}
function markAll() {
  const throughId = newest.value
  if (!throughId) return
  return write(async () => {
    await confirmDialog(
      '将当前账号全部 ' +
        unreadCount.value +
        ' 条未读消息标为已读吗？' +
        (elderId.value || category.value ? '包括筛选范围外的消息。' : '') +
        '求助进度不会改变。',
      '全部标为已读',
      {
        signal: scope.signal,
        confirmButtonText: '确认已读'
      }
    )
    if (current()) await readAllInbox(throughId)
  })
}
watch([unread, category, elderId], () => {
  items.value = []
  cursor.value = null
  void load()
})
useFamilyEvents(inboxEvents, (event) => {
  if (event.type === 'binding' || event.type === 'sync') {
    if (event.action === 'unbound' || event.type === 'sync') {
      items.value = []
      members.value = []
      cursor.value = null
      unreadCount.value = null
    }
    void loadMembers()
  }
  return load()
})
onMounted(() => {
  void loadMembers()
  void load()
})
onScopeDispose(() => scope.abort())
</script>

<style scoped>
.inbox-page {
  max-width: 920px;
  margin: auto;
  color: var(--ds-ink);
  overflow-wrap: anywhere;
}
header,
.filters,
.row,
.meta,
.actions {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 12px;
}
header,
.row {
  justify-content: space-between;
}
h1,
h2,
p,
ol {
  margin: 0;
}
h1 {
  font-size: clamp(26px, 4vw, 34px);
  line-height: 1.35;
  margin-bottom: 5px;
}
h2 {
  font-size: 19px;
  font-weight: 650;
  flex: 1 1 270px;
}
p,
.meta {
  color: var(--ds-muted);
}
.intro {
  margin: 18px 0;
  padding: 12px 16px;
  background: #eaf4ec;
  color: #265b43;
  border-radius: 12px;
}
.error {
  color: #96391d;
}
.filters {
  gap: 10px;
  margin-bottom: 20px;
}
.switch {
  display: flex;
  padding: 3px;
  border: 1px solid var(--ds-line);
  background: white;
  border-radius: 14px;
}
button,
select {
  display: inline-flex;
  justify-content: center;
  align-items: center;
  color: var(--ds-accent-hover);
  background: white;
  border: 1px solid var(--ds-line);
  border-radius: 11px;
  min-height: 46px;
  padding: 6px 16px;
  font: inherit;
  font-weight: 650;
  cursor: pointer;
  max-width: 100%;
}
button:hover:not(:disabled),
select:hover {
  border-color: var(--ds-accent);
  background: #e6f4eb;
}
.switch button {
  border: 0;
  min-height: 44px;
}
button[aria-pressed='true'],
button.go {
  color: white;
  background: var(--ds-accent);
  border-color: var(--ds-accent);
}
button[aria-pressed='true']:hover:not(:disabled),
button.go:hover:not(:disabled) {
  background: var(--ds-accent-hover);
}
button:disabled {
  opacity: 0.6;
  cursor: default;
}
ol {
  padding: 0;
  list-style: none;
  border: 1px solid var(--ds-line);
  border-radius: 18px;
  overflow: hidden;
  background: white;
}
li {
  padding: clamp(16px, 3vw, 23px);
  border-left: 5px solid transparent;
}
li + li {
  border-top: 1px solid var(--ds-line);
}
li.fresh {
  border-left-color: var(--ds-accent);
  background: #f6fbf7;
}
.meta {
  font-size: 16px;
  margin-bottom: 10px;
  gap: 8px 16px;
}
.meta strong {
  color: var(--ds-accent-hover);
}
.meta .danger {
  color: #983723;
}
.state {
  margin-left: auto;
}
.fresh .state {
  font-weight: 700;
  color: #96441d;
}
.actions {
  gap: 8px;
  flex-wrap: wrap;
}
.more,
.empty {
  display: flex;
  justify-content: center;
  margin: 18px auto;
}
@media (max-width: 560px) {
  .filters {
    display: grid;
    grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
    align-items: stretch;
  }
  .filters .switch button {
    flex: 1;
    padding-inline: 2px;
  }
  .filters > select {
    min-width: 0;
    width: 100%;
  }
  .filters > button:last-child:nth-child(3) {
    grid-column: 1/-1;
  }
  .meta {
    display: grid;
    grid-template-columns: auto minmax(0, 1fr) auto;
  }
  .meta time {
    grid-area: 2/1/3/-1;
    font-size: 15px;
  }
  .state {
    grid-column: 3;
    grid-row: 1;
  }
  header h1 {
    font-size: 24px;
  }
  header p {
    font-size: 16px;
  }
  .actions {
    width: 100%;
    justify-content: flex-end;
  }
  button,
  select {
    padding: 5px 11px;
  }
  .meta,
  .actions {
    gap: 8px;
  }
}
</style>
