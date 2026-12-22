<template>
  <el-drawer
    v-model="visible"
    :title="title"
    size="min(520px, 94vw)"
    append-to-body
    destroy-on-close
    class="family-health-details-drawer"
    @closed="$emit('close')"
  >
    <div class="record-range" role="group" aria-label="记录范围">
      <el-button
        v-for="option in ranges"
        :key="option.key"
        :type="range === option.key ? 'primary' : ''"
        :aria-pressed="range === option.key"
        @click="range = option.key"
      >
        {{ option.name }}
      </el-button>
    </div>
    <el-skeleton v-if="loading" :rows="4" animated />
    <div v-else-if="failed" role="alert" class="empty">
      无法读取记录，请重试。
      <el-button @click="refresh">重新加载</el-button>
    </div>
    <p v-else-if="!records.length" class="empty">该时段暂未记录{{ metrics[detail].label }}。</p>
    <ul v-else>
      <li v-for="row in records" :key="row.id">
        <time :datetime="row.logDate">{{ formatDate(row.logDate) }}</time>
        <strong>{{ formatMetric(detail, row) }}</strong>
        <p v-if="row.quality != null">睡眠感受 {{ row.quality }}/5</p>
        <p v-if="row.wakeTimes != null">夜间醒来 {{ row.wakeTimes }} 次</p>
        <p v-if="row.note">{{ row.note }}</p>
      </li>
    </ul>
  </el-drawer>
</template>
<script setup>
import { computed, ref } from 'vue'
import { metrics, formatMetric, useRecords } from './records'
import { formatDate } from '../presentation'
const props = defineProps({
  elder: { type: Object, required: true },
  detail: { type: String, required: true }
})
defineEmits(['close'])
const visible = ref(true)
const range = ref('week')
const ranges = [
  { key: 'week', name: '近一周' },
  { key: 'month', name: '近一月' }
]
const title = computed(() => `${props.elder.name || '家人'}的${metrics[props.detail].label}记录`)
const { rows, failed, loading, refresh } = useRecords(() => ({
  id: props.elder.id,
  load: metrics[props.detail].request,
  params: { range: range.value }
}))
const records = computed(() =>
  [...rows.value].sort((a, b) => String(b.logDate).localeCompare(String(a.logDate)))
)
</script>
<style scoped>
.record-range {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  margin-bottom: 20px;
}
.record-range .el-button,
.empty .el-button {
  min-height: 44px;
  font-size: 16px;
}
.empty {
  display: grid;
  justify-items: center;
  gap: 12px;
  margin: 24px 0;
  text-align: center;
  color: var(--ds-muted);
  font-size: 17px;
}
ul {
  list-style: none;
  padding: 0;
  margin: 0;
}
li {
  display: flex;
  flex-wrap: wrap;
  justify-content: space-between;
  padding: 17px 0;
  border-top: 1px solid var(--ds-line);
  gap: 7px 16px;
  color: var(--ds-text);
  font-size: 17px;
}
li p {
  flex: 0 0 100%;
  font-size: 16px;
  margin: 0;
  color: var(--ds-muted);
  overflow-wrap: anywhere;
}
</style>
