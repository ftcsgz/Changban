<template>
  <section class="health-summary" aria-label="最近健康记录">
    <RouterLink v-if="insight.pendingHelpCount" to="/family/care#help" class="family-alert">
      <strong>有 {{ insight.pendingHelpCount }} 条求助待处理</strong>
      <span>去处理求助</span>
    </RouterLink>
    <div class="family-panel summary-line">
      <div>
        <p>最近测量</p>
        <strong>{{ formatHealth(insight.latestHealth) }}</strong>
        <span v-if="insight.latestHealth?.recordDate">
          {{ formatDate(insight.latestHealth.recordDate) }}
        </span>
      </div>
      <p>仅展示家人填写的记录，不能代替医疗诊断。</p>
      <el-button @click="$emit('refresh')">刷新概览</el-button>
    </div>
  </section>
</template>
<script setup>
import { formatDate, formatHealth } from '../presentation'
defineProps({ insight: { type: Object, required: true } })
defineEmits(['refresh'])
</script>
<style scoped>
.health-summary {
  display: grid;
  gap: 16px;
  min-width: 0;
}
.health-summary a {
  text-decoration: none;
}
.health-summary a span {
  text-decoration: underline;
  text-underline-offset: 4px;
}
.health-summary .summary-line {
  display: flex;
  align-items: center;
  gap: 14px 30px;
  flex-wrap: wrap;
  background: linear-gradient(120deg, #e8f5ed, #fffcf3);
}
.summary-line div {
  flex: 1 1 260px;
}
.summary-line p,
.summary-line span {
  color: var(--ds-muted);
  margin: 0;
}
.summary-line strong {
  font-size: clamp(20px, 2vw, 24px);
  display: block;
  margin: 3px 0;
  overflow-wrap: anywhere;
}
.summary-line > p {
  max-width: 300px;
}
</style>
