<template>
  <aside v-if="visible" class="recovery-nudge" aria-label="账号找回提醒">
    <p role="status">先保存备用码，忘记密码时就能找回账号。</p>
    <div>
      <RouterLink :to="root + '/security'">去设置</RouterLink>
      <button type="button" @click="visible = false">暂不设置</button>
    </div>
  </aside>
</template>

<script setup>
import { ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { securitySettings } from '@/api/recovery'
import { needsRecoverySetup } from './loginFlow'

const route = useRoute()
const root = localStorage.getItem('userRole') === 'ROLE_FAMILY' ? '/family' : '/elder'
const userId = localStorage.getItem('userId')
const visible = ref(false)
let checked = false

watch(
  () => route.path,
  async (path, _, onCleanup) => {
    visible.value = false
    if (checked || !userId || path !== root + '/home') return
    checked = true
    const key = 'changban:recovery-checked:' + userId
    const controller = new AbortController()
    onCleanup(() => controller.abort())
    try {
      if (sessionStorage.getItem(key)) return
      const settings = await securitySettings({ skipLoading: true, signal: controller.signal })
      if (controller.signal.aborted || localStorage.getItem('userId') !== userId) return
      visible.value = needsRecoverySetup(settings)
      sessionStorage.setItem(key, '1')
    } catch {
      // An optional reminder must not interrupt the home page on a failed read.
    }
  },
  { immediate: true }
)
</script>

<style scoped>
.recovery-nudge {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 0 16px;
  padding: 6px 16px;
  margin-bottom: 16px;
  background: #eaf4ed;
  border-radius: 14px;
  color: var(--ds-text);
  font-size: 16px;
  line-height: 1.6;
}
.recovery-nudge div {
  display: flex;
  gap: 20px;
  margin-left: auto;
}
.recovery-nudge a,
.recovery-nudge button {
  display: inline-flex;
  align-items: center;
  min-height: 44px;
  cursor: pointer;
}
.recovery-nudge a {
  color: var(--ds-accent-hover);
  font-weight: 700;
}
.recovery-nudge button {
  background: none;
  border: none;
  font: inherit;
  color: var(--ds-muted);
}
</style>
