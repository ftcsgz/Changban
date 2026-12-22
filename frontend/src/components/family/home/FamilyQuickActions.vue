<template>
  <section class="family-panel contact-panel" aria-label="联系家人">
    <div class="family-panel-heading">
      <h2>
        <el-icon aria-hidden="true"><i-ep-Phone /></el-icon>
        联系{{ elder.name || '家人' }}
      </h2>
    </div>
    <template v-if="number">
      <p class="number">{{ number }}</p>
      <div class="buttons">
        <a :href="'tel:' + number" class="family-action">致电{{ elder.name || '家人' }}</a>
        <el-button @click="copyNumber">复制号码</el-button>
      </div>
    </template>
    <p v-else>暂无可拨打的号码，可以在下方留言。</p>
    <div class="links">
      <RouterLink class="family-inline-link" to="/family/health">
        <el-icon aria-hidden="true"><i-ep-TrendCharts /></el-icon>
        健康记录
      </RouterLink>
      <RouterLink class="family-inline-link" to="/family/care">
        <el-icon aria-hidden="true"><i-ep-Calendar /></el-icon>
        关怀安排
      </RouterLink>
    </div>
  </section>
</template>
<script setup>
import { computed } from 'vue'
import { message } from '@/utils/feedback'
import { dialablePhone } from '../presentation'
const props = defineProps({ elder: { type: Object, required: true } })
const number = computed(() => dialablePhone(props.elder.phone))
async function copyNumber() {
  const current = number.value
  try {
    await navigator.clipboard.writeText(current)
    if (number.value === current) message.success('号码已复制')
  } catch {
    if (number.value === current) message.warning('无法自动复制，请长按或选中号码复制。')
  }
}
</script>
<style scoped>
.contact-panel {
  display: flex;
  flex-direction: column;
  justify-content: center;
}
.contact-panel h2 {
  overflow-wrap: anywhere;
}
.contact-panel h2 .el-icon {
  flex: none;
}
.number {
  margin: 0;
  font-size: clamp(23px, 2.4vw, 30px);
  letter-spacing: 0.035em;
  font-variant-numeric: tabular-nums;
  user-select: all;
  overflow-wrap: anywhere;
}
.buttons {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin: 17px 0 23px;
}
.buttons > * {
  flex: 1;
  white-space: nowrap;
}
.links {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 6px;
  border-top: 1px solid var(--ds-line);
  padding-top: 13px;
}
.links .el-icon {
  font-size: 19px;
}
</style>
