<template>
  <section class="family-panel trend" aria-labelledby="family-health-trend-title">
    <header class="family-panel-heading">
      <h2 id="family-health-trend-title">
        <el-icon aria-hidden="true"><i-ep-TrendCharts /></el-icon>
        测量趋势
      </h2>
      <div class="trend__controls">
        <div class="trend__type-switch" role="group" aria-label="选择指标">
          <button
            v-for="(label, key) in types"
            :key="key"
            type="button"
            :aria-pressed="type === key"
            @click="type = key"
          >
            {{ label }}
          </button>
        </div>
        <div class="trend__range-switch" role="group" aria-label="选择时间范围">
          <button
            v-for="(label, key) in ranges"
            :key="key"
            type="button"
            :aria-pressed="range === key"
            @click="range = key"
          >
            {{ label }}
          </button>
        </div>
      </div>
    </header>
    <div v-if="loading" aria-busy="true"><el-skeleton :rows="5" animated /></div>
    <div v-else-if="failed" class="family-alert" role="alert">
      无法加载{{ types[type] }}趋势，请重试。
      <el-button @click="refresh">重新加载</el-button>
    </div>
    <template v-else-if="records.length">
      <HealthTrendChart :records="records" :health-type="type" :height="290" />
      <details>
        <summary>查看{{ types[type] }}明细（{{ records.length }} 条）</summary>
        <ul>
          <li v-for="row in latestFirst" :key="row.id">
            <time :datetime="row.recordDate">{{ formatDate(row.recordDate) }}</time>
            <strong>{{ formatHealth(row) }}</strong>
          </li>
        </ul>
      </details>
    </template>
    <p v-else class="trend__empty">{{ ranges[range] }}暂无{{ types[type] }}记录。</p>
  </section>
</template>
<script setup>
import { computed, ref } from 'vue'
import HealthTrendChart from '@/components/elder/health/HealthTrendChart.vue'
import { getHealthRecords } from '@/api/health'
import { buildHealthRecordsQuery } from '@/utils/healthRecords'
import { useRecords } from './records'
import { formatDate, formatHealth } from '../presentation'

const props = defineProps({ elderId: { type: [Number, String], required: true } })
const types = { BP: '血压', GLUCOSE: '血糖', HEART_RATE: '心率' }
const ranges = { week: '近一周', month: '近一月' }
const type = ref('BP')
const range = ref('week')
const {
  rows: records,
  loading,
  failed,
  refresh
} = useRecords(() => ({
  id: props.elderId,
  load: getHealthRecords,
  params: buildHealthRecordsQuery(type.value, range.value)
}))
const latestFirst = computed(() => [...records.value].reverse())
</script>
<style scoped>
.trend__controls {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
}
.trend__controls > div {
  display: flex;
  gap: 4px;
  background: #f2f6f2;
  border-radius: 14px;
  padding: 4px;
}
.trend__controls button {
  border-radius: 11px;
  background: transparent;
  color: var(--ds-text);
  padding: 6px 15px;
  min-height: 44px;
  cursor: pointer;
  font-weight: 650;
  font-size: 16px;
}
.trend__controls button:hover {
  background: #dfede3;
}
.trend__controls button[aria-pressed='true'] {
  background: var(--ds-accent);
  color: #fff;
}
details {
  margin-top: 18px;
}
summary {
  color: var(--ds-accent-hover);
  cursor: pointer;
  min-height: 44px;
  padding: 9px 0;
  font-weight: 700;
}
ul {
  padding: 0;
  list-style: none;
  margin: 0;
}
li {
  padding: 12px 0;
  display: flex;
  flex-wrap: wrap;
  gap: 6px 20px;
  justify-content: space-between;
  border-top: 1px solid var(--ds-line);
}
.trend__empty {
  display: grid;
  min-height: 132px;
  place-items: center;
  border-top: 1px solid var(--ds-line);
  margin: 0;
  color: var(--ds-muted);
}
@media (max-width: 620px) {
  .trend__controls {
    width: 100%;
  }
  .trend__controls > div {
    flex: auto;
  }
  .trend__controls button {
    flex: 1;
    padding-inline: 8px;
  }
}
</style>
