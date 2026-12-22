<template>
  <router-link
    :to="elder ? '/elder/inbox' : '/family/inbox'"
    class="inbox-link"
    :aria-label="label"
    :title="label"
  >
    <el-icon aria-hidden="true"><Message /></el-icon>
    <span class="caption">消息</span>
    <strong v-if="failed || total" class="badge" :class="{ failed }" aria-hidden="true">
      {{ failed ? '?' : total > 99 ? '99+' : total }}
    </strong>
  </router-link>
</template>

<script setup>
import { Message } from '@element-plus/icons-vue'
import { ref, computed, onMounted, onScopeDispose } from 'vue'
import { useFamilyEvents } from '@/composables/useFamilyEvents'
import { countInbox, inboxEvents } from '@/api/inbox'

defineProps({ elder: Boolean })
const total = ref(null),
  failed = ref(false)
const label = computed(() =>
  failed.value
    ? '消息中心，未读数暂不可用，点此查看'
    : total.value == null
      ? '消息中心，正在核对未读数'
      : '消息中心，' + total.value + ' 条未读'
)
const token = localStorage.getItem('authToken')
let version = 0
async function refresh() {
  const n = ++version
  const current = () => n === version && token === localStorage.getItem('authToken')
  try {
    const result = await countInbox()
    if (!current()) return
    if (!Number.isSafeInteger(result?.unreadCount) || result.unreadCount < 0) throw new Error()
    total.value = result.unreadCount
    failed.value = false
  } catch {
    if (current()) failed.value = true
  }
}
useFamilyEvents(inboxEvents, refresh)
onMounted(() => {
  window.addEventListener('changban:inbox-read', refresh)
  void refresh()
})
onScopeDispose(() => {
  version++
  window.removeEventListener('changban:inbox-read', refresh)
})
</script>

<style scoped>
.inbox-link {
  position: relative;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 44px;
  min-height: 44px;
  color: var(--ds-accent);
  text-decoration: none;
  font-size: 23px;
  gap: 6px;
  border-radius: 22px;
}
.inbox-link:hover,
.inbox-link.router-link-active {
  background: #e6f4e9;
}
.caption {
  font-weight: 700;
  font-size: 16px;
  white-space: nowrap;
}
.badge {
  position: absolute;
  right: -3px;
  top: -1px;
  border-radius: 20px;
  background: #ac361e;
  color: white;
  min-width: 19px;
  padding: 0 4px;
  line-height: 19px;
  text-align: center;
  font-size: 13px;
}
.badge.failed {
  background: #795121;
}
@media (max-width: 1240px) {
  .caption {
    display: none;
  }
}
</style>
