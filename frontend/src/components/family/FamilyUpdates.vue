<template>
  <aside v-if="offline" class="sync-note" role="status">
    实时连接中断，正在重连。恢复后会自动更新。
  </aside>
  <aside
    v-for="notice in notices"
    :key="notice.persistent ? 'pending' : 'recent'"
    class="update"
    :class="{ urgent: notice.urgent, anchored: route.hash && !(liveAlert && notice.urgent) }"
    :role="notice.urgent ? 'alert' : 'status'"
  >
    <button type="button" class="open" @click="open(notice)">
      <el-icon aria-hidden="true"><Bell /></el-icon>
      <span>{{ label(notice) }}</span>
      <span class="link">{{ notice.type === 'help' ? '查看进度' : '查看' }}</span>
    </button>
    <button
      v-if="!notice.persistent"
      type="button"
      class="dismiss"
      aria-label="收起提示"
      @click="dismiss(notice)"
    >
      <el-icon><Close /></el-icon>
    </button>
    <button v-else-if="requests.size > 1" class="dismiss" type="button" @click="rotate(notice)">
      下一位
    </button>
  </aside>
  <aside v-if="failed && !offline" class="sync-note" role="alert">
    暂时无法核对所有家人的求助。
    <button type="button" @click="refresh">重新核对</button>
  </aside>
</template>
<script setup>
import { computed, ref, onMounted, onScopeDispose, reactive, watch } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { Bell, Close } from '@element-plus/icons-vue'
import { useFamilyEvents } from '@/composables/useFamilyEvents'
import { getFamilyHelp } from '@/api/family'
import { helpStage } from '@/utils/helpProgress'
const props = defineProps({ elder: Boolean, offline: Boolean })
const router = useRouter()
const route = useRoute()
const me = Number(localStorage.getItem('userId'))
const transient = ref(null)
const requests = reactive(new Map())
const liveAlert = ref(false)
const selected = ref(null)
const priority = { unclaimed: 0, unknown: 1, claimed: 2, contacted: 3 }
const ordered = computed(() =>
  [...requests.values()].sort((a, b) => priority[a.stage] - priority[b.stage])
)
const notices = computed(() =>
  [requests.get(selected.value) || ordered.value[0], transient.value].filter(Boolean)
)
watch(
  () => route.fullPath,
  () => {
    liveAlert.value = false
  }
)
const names = ref(new Map())
const failed = ref(false)
const config = { skipLoading: true, skipErrorMessage: true }
function label(n) {
  const name = names.value.get(n.elderId) || '家人'
  if (n.persistent) {
    const count = requests.size > 1 ? '（共 ' + requests.size + ' 位）' : ''
    if (failed.value || props.offline) return name + '的求助进度待核对' + count
    if (n.stage === 'unclaimed')
      return (
        name +
        '有站内求助，' +
        (n.unclaimedCount ? n.unclaimedCount + ' 条' : '') +
        '待接手，请尽快联系' +
        count
      )
    if (n.stage === 'claimed' && n.pendingCount === 1 && n.handlerName)
      return n.handlerName + '已接手' + name + '的求助，待确认联系' + count
    if (n.stage === 'claimed')
      return name + '的求助已有人接手，' + n.claimedCount + ' 条待确认联系' + count
    if (n.stage === 'contacted' && n.pendingCount === 1 && n.handlerName)
      return n.handlerName + '已联系' + name + '，待完成' + count
    if (n.stage === 'contacted')
      return '已联系到' + name + '，' + n.contactedCount + ' 条待完成' + count
    return name + '有站内求助，请查看最新进度' + count
  }
  if (n.type === 'checkin') return name + '已报平安'
  if (n.type === 'help')
    return (
      {
        claimed: '家人已接手求助',
        contacted: '家人已确认取得联系',
        released: '等待其他家人接手求助',
        done: props.elder ? '家人已处理完一条求助' : name + '的一条求助已处理完成'
      }[n.action] || '求助进度已更新'
    )
  if (n.type === 'message') return '收到新的家庭留言'
  return n.action === 'taken' ? '一条服药记录已确认' : '家人更新了用药提醒'
}
let timeout,
  epoch = 0
let active = true
async function refresh() {
  if (props.elder) return
  const version = ++epoch
  try {
    const rows = await getFamilyHelp(config)
    if (!active || version !== epoch) return
    if (
      !Array.isArray(rows) ||
      rows.some(
        (r) =>
          !Number.isSafeInteger(r.elderId) ||
          !Number.isSafeInteger(r.pendingCount) ||
          r.pendingCount < 0
      )
    )
      throw new Error('求助汇总信息不完整')
    names.value = new Map(rows.map((row) => [row.elderId, row.name]))
    requests.clear()
    for (const row of rows) {
      if (!row.pendingCount) continue
      const stage = helpStage(row)
      requests.set(row.elderId, {
        ...row,
        type: 'help',
        persistent: true,
        stage,
        urgent: stage === 'unclaimed' || stage === 'unknown'
      })
    }
    if (!requests.has(selected.value)) selected.value = null
    failed.value = false
  } catch {
    if (active && version === epoch) failed.value = true
  }
}
onMounted(refresh)
function rotate(n) {
  const index = ordered.value.findIndex((row) => row.elderId === n.elderId)
  selected.value = ordered.value[(index + 1) % ordered.value.length]?.elderId
}
function dismiss(n) {
  if (n.persistent) selected.value = null
  else transient.value = null
}
async function open(n) {
  dismiss(n)
  liveAlert.value = false
  const root = props.elder ? '/elder' : '/family'
  const care = props.elder ? '/service' : '/care'
  if (!props.elder) {
    localStorage.setItem('familySelectedElderId', String(n.elderId))
    window.dispatchEvent(new CustomEvent('changban:select-elder', { detail: n.elderId }))
  }
  const path = {
    help: care + (props.elder ? '#progress' : '#help'),
    message: '/home#messages',
    reminder: care + '#medicine',
    checkin: '/home'
  }[n.type]
  await router.push(root + path)
  if (n.type === 'message') {
    const board = document.getElementById('messages')
    if (board?.tagName === 'DETAILS') board.open = true
    board?.scrollIntoView({ block: 'center' })
  }
}
// Only a user click changes the selected family member. Neither a message nor a
// background alert should interrupt work on another parent's form.
useFamilyEvents(['checkin', 'help', 'message', 'reminder', 'binding', 'sync'], async (event) => {
  const { type, elderId, action } = event
  if (type === 'binding') {
    if (action === 'unbound') {
      requests.delete(elderId)
      names.value.delete(elderId)
      if (transient.value?.elderId === elderId) transient.value = null
    }
    return refresh()
  }
  if (type === 'sync') {
    transient.value = null
    selected.value = null
    return refresh()
  }
  if (type === 'help' && !props.elder) {
    if (transient.value?.type === 'help' && transient.value.elderId === elderId)
      transient.value = null
    if (action === 'created' || action === 'released') {
      selected.value = null
      liveAlert.value = true
      requests.set(elderId, { type, elderId, persistent: true, stage: 'unclaimed', urgent: true })
    }
    void refresh()
    if (action !== 'done') return
  }
  if (event.actorId === me) return
  clearTimeout(timeout)
  transient.value = event
  timeout = setTimeout(() => {
    transient.value = null
  }, 5200)
})
onScopeDispose(() => {
  active = false
  clearTimeout(timeout)
})
</script>
<style scoped>
.sync-note {
  padding: 10px 16px;
  background: #fff2df;
  color: #804419;
  text-align: center;
  font-size: 16px;
}
.update {
  position: sticky;
  top: 86px;
  margin: 10px auto 0;
  z-index: 42;
  display: flex;
  align-items: center;
  color: #194f39;
  background: #f1fcf5;
  border: 1px solid #bddfcb;
  box-shadow: 0 8px 28px #1d463d1a;
  border-radius: 16px;
  width: max-content;
  max-width: min(420px, calc(100% - 32px));
  font-size: 16px;
}
.urgent {
  background: #fff4e6;
  color: #863d13;
  border-color: #ecbe85;
}
.update.anchored,
.update + .update {
  position: relative;
  top: auto;
  z-index: 41;
}
.update button {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 48px;
  color: inherit;
  cursor: pointer;
  background: transparent;
  border: none;
  font: inherit;
}
.update .open {
  gap: 9px;
  padding: 10px 0 10px 16px;
  min-width: 0;
  overflow-wrap: anywhere;
  text-align: left;
  font-weight: 600;
}
.open:only-child {
  padding-right: 16px;
}
.open span:not(.link) {
  text-wrap: balance;
}
.link {
  white-space: nowrap;
  text-decoration: underline;
  text-underline-offset: 4px;
}
.dismiss {
  min-width: 48px;
  padding: 0 12px;
  flex: none;
}
@media (max-width: 820px) {
  .update {
    top: 68px;
  }
}
</style>
