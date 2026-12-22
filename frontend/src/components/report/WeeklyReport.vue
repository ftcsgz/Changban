<template>
  <section class="weekly-card" aria-label="每周简报">
    <button
      type="button"
      class="weekly-toggle"
      :aria-expanded="expanded"
      aria-controls="weekly-body"
      @click="navigate(!expanded)"
    >
      <el-icon aria-hidden="true"><Calendar /></el-icon>
      <span>
        <strong>{{ elderName ? elderName + '的每周简报' : '每周简报' }}</strong>
        <small v-if="!expanded">报平安、用药、求助与健康记录</small>
      </span>
      <span class="toggle-action">{{ expanded ? '收起' : '查看上周' }}</span>
      <el-icon aria-hidden="true">
        <ArrowUp v-if="expanded" />
        <ArrowDown v-else />
      </el-icon>
    </button>
    <div v-if="expanded" id="weekly-body" :aria-busy="busy">
      <p v-if="busy" role="status">正在读取简报…</p>
      <div v-else-if="error" role="alert">
        <p>{{ error }}</p>
        <button type="button" @click="load">重试</button>
        <button v-if="week" type="button" @click="navigate(true)">返回上周</button>
      </div>
      <template v-else-if="report">
        <div class="week-navigation">
          <button
            type="button"
            :disabled="!report.previousWeek"
            @click="navigate(true, report.previousWeek)"
          >
            前一周
          </button>
          <strong aria-live="polite">{{ report.weekStart }} 至 {{ report.weekEnd }}</strong>
          <button
            type="button"
            :disabled="!report.nextWeek"
            @click="navigate(true, report.nextWeek)"
          >
            后一周
          </button>
        </div>
        <p v-if="!report.hasData" class="no-records" role="status">
          这一周暂无可汇总的记录。补录后可刷新查看。
        </p>
        <template v-else>
          <dl class="weekly-totals">
            <div>
              <dt>报平安</dt>
              <dd>{{ report.checkinDays }} 天</dd>
              <small>共 7 天</small>
            </div>
            <div>
              <dt>用药确认</dt>
              <dd>{{ report.confirmationCount }} 次</dd>
              <small>含家人代记 {{ report.familyConfirmationCount }} 次</small>
            </div>
            <div>
              <dt>发起求助</dt>
              <dd>{{ report.helpCount }} 次</dd>
              <small>目前 {{ report.openHelpCount }} 条未完成</small>
            </div>
          </dl>
          <details v-if="report.confirmations.length" class="weekly-details">
            <summary>查看用药确认明细</summary>
            <ul>
              <li v-for="(entry, i) in report.confirmations" :key="i">
                <strong>{{ entry.medicineName || '药名未记录' }} {{ entry.dosage }}</strong>
                <span v-if="entry.reminderTime">提醒时间 {{ entry.reminderTime.slice(0, 5) }}</span>
                <span>
                  {{ entry.confirmedAt.slice(5, 16).replace('T', ' ') }}
                  {{ entry.byFamily ? '家人代记' : '本人确认' }}
                </span>
              </li>
            </ul>
          </details>
          <h3>测量与生活记录</h3>
          <dl class="weekly-metrics">
            <div v-for="metric in report.metrics" :key="metric.key" :data-metric="metric.key">
              <dt>{{ labels[metric.key] }}</dt>
              <dd>{{ metricText(metric) }}</dd>
              <small v-if="metric.total != null">合计 {{ metric.total }} 步</small>
              <small v-if="metric.key === 'weight' && metric.count">
                {{ weightChange(metric) }}
              </small>
              <small v-if="metric.count">{{ metric.days }} 天 · {{ metric.count }} 条记录</small>
            </div>
          </dl>
          <p class="note">
            心率按全部有效测量取平均，睡眠与步数按有记录日取平均。其余指标展示测量范围。体重变化比较首末记录日。
          </p>
          <template v-if="trends.length">
            <h3>血压与血糖趋势</h3>
            <p class="note">
              每个点是当天的平均值。“—”表示缺少记录，折线只连接相邻的记录日。各图刻度独立。
            </p>
            <div class="trend-list">
              <WeeklyTrend
                v-for="metric in trends"
                :key="metric.key"
                :metric="metric"
                :label="labels[metric.key]"
              />
            </div>
          </template>
        </template>
        <p v-if="report.excludedMeasurements" class="note">
          {{ report.excludedMeasurements }} 条测量的数值不完整或单位不符，未计入简报。
        </p>
        <p class="note">
          用药只统计启用逐次记录后的确认。没有确认记录不代表漏服。简报仅用于回顾记录，不能代替诊断。
        </p>
        <footer>
          <small>按北京时间统计，每周一更新</small>
          <button v-if="report.nextWeek" type="button" @click="navigate(true)">返回上周</button>
          <button type="button" @click="load">刷新简报</button>
        </footer>
      </template>
    </div>
  </section>
</template>

<script setup>
import { computed, ref, watch, onBeforeUnmount } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Calendar, ArrowUp, ArrowDown } from '@element-plus/icons-vue'
import { snapshotText } from '@/utils/day'
import { getWeeklyReport } from '@/api/health'
import WeeklyTrend from './WeeklyTrend.vue'
import { useCurrentDay } from '@/composables/useFamilyEvents'

const props = defineProps({
  elderId: { type: Number, required: true },
  elderName: { type: String, default: '' }
})
const labels = {
  systolic: '收缩压',
  diastolic: '舒张压',
  glucose: '血糖',
  heartRate: '平均心率',
  sleepMinutes: '日均睡眠',
  steps: '日均步数',
  weight: '体重',
  spo2: '血氧饱和度'
}
const route = useRoute()
const router = useRouter()
const expanded = computed(() => route.hash === '#weekly')
const week = computed(() => route.query.weekStart)
const busy = ref(false)
const error = ref('')
const report = ref(null)
const trends = computed(
  () =>
    report.value?.metrics.filter(
      (metric) => metric.count && ['systolic', 'diastolic', 'glucose'].includes(metric.key)
    ) || []
)
let controller

function weightChange(metric) {
  if (metric.change == null) return '仅记录一天，无法比较'
  const dates = metric.trend
    .filter((p) => p.value != null)
    .map((p) => p.date.slice(5).replace('-', '/'))
  const change =
    metric.change === 0
      ? '无变化'
      : (metric.change > 0 ? '增加 ' : '减少 ') + Math.abs(metric.change) + ' kg'
  return dates[0] + ' 至 ' + dates.at(-1) + '，' + change
}

function metricText(metric) {
  if (!metric.count) return '未记录'
  if (metric.key === 'heartRate') return metric.average + ' bpm'
  if (metric.average != null) return snapshotText(metric.key, { [metric.key]: metric.average })
  const range =
    metric.minimum === metric.maximum ? metric.minimum : metric.minimum + ' – ' + metric.maximum
  return range + ' ' + metric.unit
}

function navigate(open, weekStart) {
  router.replace({
    path: route.path,
    query: { ...route.query, weekStart },
    hash: open ? '#weekly' : ''
  })
}

async function load() {
  controller?.abort()
  report.value = null
  error.value = ''
  if (!expanded.value) return
  controller = new AbortController()
  const { signal } = controller
  busy.value = true
  const id = props.elderId
  const start = week.value
  try {
    const data = await getWeeklyReport(id, start, signal)
    if (signal.aborted) return
    if (
      data?.elderId !== id ||
      (start && data.weekStart !== start) ||
      !Array.isArray(data.metrics) ||
      !Array.isArray(data.confirmations)
    ) {
      throw new Error('简报信息不完整')
    }
    report.value = data
  } catch (e) {
    if (!signal.aborted)
      error.value =
        e.response?.status === 400 ? '请选择已结束的一周。' : '暂时无法读取简报，请稍后重试。'
  } finally {
    if (!signal.aborted) busy.value = false
  }
}
watch([expanded, week, () => props.elderId, useCurrentDay()], load, { immediate: true })
onBeforeUnmount(() => controller?.abort())
</script>

<style scoped>
.weekly-card {
  min-width: 0;
  border: 1px solid #cbded1;
  border-radius: 18px;
  color: var(--ds-text);
  background: var(--ds-surface, white);
  font-size: 17px;
  line-height: 1.5;
  overflow-wrap: anywhere;
}
.weekly-card button,
summary {
  color: var(--ds-accent-hover);
  font: inherit;
  font-weight: 650;
  min-height: 46px;
  cursor: pointer;
  background: none;
  border: 0;
  padding: 8px 10px;
}
.weekly-card button:disabled {
  color: var(--ds-muted);
  opacity: 0.65;
  cursor: default;
}
.weekly-card button:enabled:hover,
summary:hover {
  text-decoration: underline;
}
.weekly-card .weekly-toggle {
  width: 100%;
  background: linear-gradient(110deg, #eaf5ed, #fbfaee);
  display: flex;
  align-items: center;
  gap: 12px;
  border-radius: 17px;
  text-align: left;
  padding: 16px 20px;
}
.weekly-toggle strong {
  font-size: 21px;
  color: var(--ds-text);
}
.weekly-toggle .el-icon {
  font-size: 22px;
  flex: none;
}
.toggle-action {
  margin-left: auto;
  white-space: nowrap;
}
#weekly-body {
  padding: clamp(14px, 2vw, 24px);
}
.week-navigation,
footer {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}
.week-navigation button,
#weekly-body [role='alert'] button {
  border: 1px solid var(--ds-line);
  border-radius: 12px;
}
.weekly-card dl,
dd,
p {
  margin: 0;
}
.weekly-card dl {
  display: grid;
  gap: 12px;
  margin-top: 16px;
}
.weekly-card dt {
  color: var(--ds-muted);
}
.weekly-card dd {
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}
.weekly-card small,
.note {
  display: block;
  font-weight: 400;
  color: var(--ds-muted);
  font-size: 16px;
}
.weekly-toggle small {
  text-wrap: balance;
}
.weekly-totals {
  grid-template-columns: repeat(3, minmax(0, 1fr));
}
.weekly-totals div {
  background: #f0f7f3;
  padding: 14px;
  border-radius: 13px;
}
.weekly-totals dd {
  font-size: 25px;
  color: var(--ds-accent-hover);
}
.weekly-metrics {
  grid-template-columns: repeat(4, minmax(0, 1fr));
}
.trend-list {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(min(300px, 100%), 1fr));
  gap: 8px 24px;
  margin-top: 14px;
}
.weekly-metrics div {
  border-top: 1px solid var(--ds-line);
  padding-top: 10px;
}
.weekly-card h3,
.note,
.no-records,
.weekly-details {
  margin: 14px 0 0;
}
.weekly-details ul {
  margin: 0;
  padding: 0;
  list-style: none;
}
.weekly-details li {
  display: flex;
  gap: 4px 16px;
  flex-wrap: wrap;
  padding-block: 8px;
  border-bottom: 1px solid var(--ds-line);
}
footer {
  margin-top: 12px;
}
footer small {
  margin-right: auto;
}
@media (max-width: 800px) {
  .weekly-metrics {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
@media (max-width: 570px) {
  .weekly-card .weekly-toggle {
    padding: 12px;
    gap: 6px;
  }
  .weekly-toggle .el-icon:first-child {
    display: none;
  }
  .week-navigation strong {
    order: -1;
    width: 100%;
    text-align: center;
  }
  .weekly-totals {
    grid-template-columns: minmax(0, 1fr);
  }
  .weekly-totals div {
    display: grid;
    grid-template-columns: 1fr auto;
    align-items: center;
    padding: 10px 14px;
  }
  .weekly-totals dd {
    grid-column: 2;
    grid-row: 1 / 3;
  }
}
</style>
