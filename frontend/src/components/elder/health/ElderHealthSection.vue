<template>
  <section class="measure">
    <header>
      <h2>测量记录</h2>
      <el-button type="primary" class="elder-health-section__add" @click="openRecord">
        <el-icon><i-ep-Plus /></el-icon>
        添加健康记录
      </el-button>
    </header>
    <div class="filters">
      <div
        v-for="group in groups"
        :key="group.label"
        role="group"
        :aria-label="group.label"
        class="tabs"
      >
        <button
          v-for="(name, type) in group.items"
          :key="type"
          :aria-pressed="group.metric ? currentHealthType === type : selectedRange === type"
          @click="group.metric ? changeMetric(type) : changeRange(type)"
        >
          {{ name }}
        </button>
      </div>
    </div>
    <div v-if="selectedRange === 'custom'" class="custom">
      <label>
        开始
        <input v-model="start" type="date" :max="dayKey()" @input="rangeError = ''" />
      </label>
      <label>
        结束
        <input v-model="end" type="date" :min="start" :max="dayKey()" @input="rangeError = ''" />
      </label>
      <el-button plain type="primary" @click="filterDates">查询</el-button>
      <p v-if="rangeError" class="field-issue" role="alert">{{ rangeError }}</p>
    </div>
    <p v-if="chartLoading" role="status">正在读取测量记录…</p>
    <p v-else-if="error" role="alert">
      暂时无法读取记录
      <el-button text @click="load">重试</el-button>
    </p>
    <template v-else-if="healthRecords.length">
      <div class="latest">
        <small>最近一次 · {{ latest.recordDate }}</small>
        <strong>{{ valueText(latest) }}</strong>
      </div>
      <HealthTrendChart
        :records="healthRecords"
        :health-type="currentHealthType"
        :elder-mode="elderMode"
        :height="245"
      />
      <details>
        <summary>记录明细（{{ healthRecords.length }} 条）</summary>
        <ul>
          <li v-for="r in [...healthRecords].reverse()" :key="r.id">
            <time>{{ r.recordDate }}</time>
            <strong>{{ valueText(r) }}</strong>
          </li>
        </ul>
      </details>
    </template>
    <div v-else class="empty">
      <el-icon><i-ep-TrendCharts /></el-icon>
      <strong>这段时间还没有{{ metrics[currentHealthType] }}记录</strong>
      <el-button type="primary" plain @click="openRecord">添加第一条记录</el-button>
    </div>
    <el-dialog
      v-model="addHealthDialogVisible"
      title="添加健康记录"
      width="min(92vw, 450px)"
      :close-on-click-modal="false"
      :show-close="!submitting"
      :close-on-press-escape="!submitting"
    >
      <el-form
        label-position="top"
        :disabled="submitting"
        novalidate
        @submit.prevent="save"
        @input="issues.save = ''"
      >
        <el-form-item label="记录类型">
          <el-select v-model="newHealthRecord.type" @change="switchMetric">
            <el-option v-for="(name, key) in metrics" :key="key" :value="key" :label="name" />
          </el-select>
        </el-form-item>
        <template v-if="newHealthRecord.type === 'BP'">
          <el-form-item label="高压（收缩压）· mmHg">
            <el-input-number
              v-model="newHealthRecord.systolic"
              :min="1"
              :precision="0"
              aria-label="高压（收缩压）"
              :aria-invalid="!!issues.systolic"
              @update:model-value="issues.systolic = ''"
            />
            <p v-if="issues.systolic" class="field-issue" role="alert">{{ issues.systolic }}</p>
          </el-form-item>
          <el-form-item label="低压（舒张压）· mmHg">
            <el-input-number
              v-model="newHealthRecord.diastolic"
              :min="1"
              :precision="0"
              aria-label="低压（舒张压）"
              :aria-invalid="!!issues.diastolic"
              @update:model-value="issues.diastolic = ''"
            />
            <p v-if="issues.diastolic" class="field-issue" role="alert">{{ issues.diastolic }}</p>
          </el-form-item>
        </template>
        <el-form-item
          v-else
          :label="newHealthRecord.type === 'GLUCOSE' ? '血糖（mmol/L）' : '心率（次/分）'"
        >
          <el-input-number
            v-model="newHealthRecord.value"
            :min="0"
            :precision="newHealthRecord.type === 'GLUCOSE' ? 2 : 0"
            :aria-label="metrics[newHealthRecord.type]"
            :aria-invalid="!!issues.value"
            @update:model-value="issues.value = ''"
          />
          <p v-if="issues.value" class="field-issue" role="alert">{{ issues.value }}</p>
        </el-form-item>
        <label class="date-label">
          记录日期
          <input
            v-model="newHealthRecord.recordDate"
            type="date"
            required
            :max="dayKey()"
            @input="issues.date = ''"
          />
        </label>
        <p v-if="issues.date" class="field-issue" role="alert">{{ issues.date }}</p>
        <p v-if="issues.save" class="field-issue" role="alert">{{ issues.save }}</p>
      </el-form>
      <template #footer>
        <el-button :disabled="submitting" @click="addHealthDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="save">保存记录</el-button>
      </template>
    </el-dialog>
  </section>
</template>
<script setup>
import { computed, onMounted, ref } from 'vue'
import HealthTrendChart from './HealthTrendChart.vue'
import { useHealthRecords } from '@/composables/useHealthRecords'
import { useHealthTrend } from '@/composables/useHealthTrend'
import { dayKey } from '@/utils/day'
import { message } from '@/utils/feedback'
const props = defineProps({
  userId: { type: [Number, String], required: true },
  elderMode: Boolean
})
const {
  healthRecords,
  chartLoading,
  currentHealthType,
  loadHealthTrend,
  setHealthType,
  setRange,
  onHealthDateRangeChange
} = useHealthTrend()
const {
  newHealthRecord,
  addHealthDialogVisible,
  submitting,
  showAddHealthRecordDialog,
  submitHealthRecord
} = useHealthRecords()
const metrics = { BP: '血压', GLUCOSE: '血糖', HEART_RATE: '心率' }
const groups = [
  { label: '健康指标', items: metrics, metric: true },
  { label: '时间范围', items: { week: '近7天', month: '近一月', custom: '自选日期' } }
]
const latest = computed(() => healthRecords.value.at(-1))
const issues = ref({})
const rangeError = ref('')
function openRecord() {
  issues.value = {}
  showAddHealthRecordDialog(currentHealthType.value)
}
function switchMetric() {
  issues.value = {}
  newHealthRecord.value.value = null
}
const selectedRange = ref('week'),
  start = ref(dayKey(new Date(Date.now() - 6 * 86400000))),
  end = ref(dayKey()),
  error = ref(false)
let version = 0
function valueText(r) {
  return r.type === 'BP'
    ? r.systolic + ' / ' + r.diastolic + ' mmHg'
    : r.value + ' ' + (r.unit || '')
}
async function load() {
  const current = ++version
  error.value = false
  try {
    await loadHealthTrend(props.userId, { skipLoading: true, skipErrorMessage: true })
  } catch {
    if (current === version) error.value = true
  }
}
function changeMetric(type) {
  setHealthType(type)
  load()
}
function changeRange(type) {
  rangeError.value = ''
  selectedRange.value = type
  if (type === 'custom') {
    filterDates()
    return
  }
  setRange(type)
  load()
}
function filterDates() {
  rangeError.value = ''
  if (
    !start.value ||
    !end.value ||
    end.value < start.value ||
    end.value > dayKey() ||
    Date.parse(end.value) - Date.parse(start.value) > 365 * 86400000
  ) {
    rangeError.value = '结束日期不能早于开始日期，也不能晚于今天。一次最多查看 366 天。'
    return
  }
  onHealthDateRangeChange([start.value, end.value])
  load()
}
async function save() {
  if (submitting.value) return
  const record = newHealthRecord.value
  const errors = {}
  if (record.type === 'BP') {
    if (!record.systolic) errors.systolic = '请填写高压（收缩压）。'
    if (!record.diastolic) errors.diastolic = '请填写低压（舒张压）。'
  } else if (!record.value) errors.value = '请填写大于 0 的' + metrics[record.type] + '数值。'
  if (!record.recordDate || record.recordDate > dayKey()) {
    errors.date = '请选择今天或更早的日期。'
  }
  issues.value = errors
  if (Object.keys(errors).length) return
  try {
    const result = await submitHealthRecord(props.userId, { skipErrorMessage: true })
    if (!result.ok) {
      issues.value.save = '请核对上面的测量值。'
      return
    }
    addHealthDialogVisible.value = false
    message.success('健康记录已保存')
    setHealthType(record.type)
    if (record.recordDate < dayKey(new Date(Date.now() - 6 * 86400000))) {
      start.value = end.value = record.recordDate
      changeRange('custom')
    } else changeRange('week')
  } catch (err) {
    issues.value.save = err.message || '暂时无法保存，填写的内容已保留。'
  }
}
onMounted(load)
</script>
<style scoped>
.measure {
  display: grid;
  gap: 18px;
  grid-template-columns: minmax(0, 1fr);
}
header,
.filters,
.custom,
li {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
}
.tabs {
  display: flex;
  background: #eff4f0;
  padding: 4px;
  border-radius: 14px;
}
.tabs button {
  min-height: 46px;
  min-width: 76px;
  padding: 0 17px;
  color: var(--ds-muted);
  font-size: 17px;
  font-weight: 600;
  border-radius: 11px;
}
.tabs button[aria-pressed='true'] {
  background: var(--ds-accent);
  color: white;
}
.empty {
  background: #f7faf8;
  display: grid;
  gap: 8px;
  justify-items: center;
  border-radius: 16px;
  text-align: center;
  padding: 34px 12px;
}
.empty .el-icon {
  font-size: 32px;
  color: var(--ds-accent);
}
.empty p,
.latest small {
  color: var(--ds-muted);
  font-size: 16px;
}
.latest strong {
  display: block;
  font-size: 24px;
}
input[type='date'] {
  display: block;
  max-width: 100%;
  min-width: 0;
  min-height: 48px;
  padding: 6px;
  border: 1px solid #cadbd0;
  border-radius: 10px;
  font-size: 16px;
}
.custom label {
  min-width: 0;
  font-size: 16px;
}
summary,
li {
  padding: 12px 0;
  border-top: 1px solid var(--ds-line);
}
summary {
  color: var(--ds-accent);
  font-weight: 650;
}
@media (max-width: 640px) {
  .tabs {
    width: 100%;
  }
  .tabs button {
    flex: 1;
    min-width: 0;
    padding: 0;
    font-size: 16px;
  }
  .custom {
    display: grid;
    grid-template-columns: 1fr 1fr;
  }
  .custom .el-button,
  .custom .field-issue {
    grid-column: 1/-1;
  }
  .elder-health-section__add {
    padding: 0 10px;
    font-size: 16px;
  }
  .measure header {
    gap: 6px;
  }
}
</style>
