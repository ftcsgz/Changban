<template>
  <div v-if="latest" class="help-progress">
    <p>
      <strong>{{ latest.actorName }}</strong>
      {{ labels[latest.eventAction] }}
      <time :datetime="latest.createdAt">{{ formatDate(latest.createdAt) }}</time>
    </p>
    <details v-if="log.progress.length > 1">
      <summary>处理记录（{{ log.progress.length }}）</summary>
      <ol>
        <li v-for="step in log.progress" :key="step.id">
          <span>{{ step.actorName }} {{ labels[step.eventAction] }}</span>
          <time :datetime="step.createdAt">{{ formatDate(step.createdAt) }}</time>
        </li>
      </ol>
    </details>
  </div>
</template>
<script setup>
import { computed } from 'vue'
import { formatDate } from './presentation'

const props = defineProps({ log: { type: Object, required: true } })
const latest = computed(() => props.log.progress?.at(-1))
const labels = {
  claimed: '已接手，待确认联系',
  contacted: '已确认取得联系',
  done: '已处理完成',
  released: '已请其他家人接手',
  unbound: '已解除绑定，等待其他家人接手'
}
</script>
<style scoped>
.help-progress {
  width: 100%;
  color: var(--ds-ink);
  font-size: 16px;
  font-weight: 500;
  overflow-wrap: anywhere;
}
p,
ol {
  margin: 0;
}
time {
  color: var(--ds-muted);
  display: inline-block;
}
summary {
  min-height: 44px;
  line-height: 44px;
  cursor: pointer;
  color: var(--ds-accent-hover);
  font-weight: 700;
}
ol {
  padding: 0 0 0 16px;
  border-left: 2px solid #9ac4b0;
}
li {
  list-style: none;
  margin: 5px 0;
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  gap: 4px 10px;
}
</style>
