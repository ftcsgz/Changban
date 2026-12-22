<template>
  <section
    class="family-panel status-card"
    :class="{ urgent }"
    aria-label="今日近况"
    aria-live="polite"
  >
    <div v-if="busy" aria-busy="true"><el-skeleton animated :rows="4" /></div>
    <div v-else-if="error || !insight" class="status-error" role="alert">
      <h2>近况暂不可用</h2>
      <p>{{ error || '未获取到最新数据。' }}</p>
      <div>
        <el-button type="primary" @click="$emit('refresh')">重新加载</el-button>
        <RouterLink class="family-inline-link" to="/family/care#help">
          查看{{ name }}的求助
        </RouterLink>
      </div>
    </div>
    <template v-else>
      <header>
        <span class="status-symbol" aria-hidden="true">
          <el-icon>
            <i-ep-Warning v-if="urgent" />
            <i-ep-Clock v-else-if="pending" />
            <i-ep-CircleCheck v-else-if="insight.checkedInToday" />
            <i-ep-Clock v-else />
          </el-icon>
        </span>
        <div>
          <h2>
            {{
              pending
                ? `有 ${pending} 条求助待处理`
                : insight.checkedInToday
                  ? '今日已报平安'
                  : '今天还没有报平安'
            }}
          </h2>
          <p v-if="pending">
            <span v-if="insight.checkedInToday">今日 {{ checkin }} 已报平安。</span>
            {{ helpBreakdown(insight) }}
          </p>
          <p v-else>
            {{
              insight.checkedInToday
                ? checkin
                  ? `报平安时间 ${checkin}`
                  : '已记录今日报平安'
                : '可以打电话或留言问候。'
            }}
          </p>
        </div>
        <RouterLink
          :class="urgent ? 'family-action help-link' : 'family-inline-link'"
          to="/family/care#help"
        >
          {{ name }} · {{ urgent ? '去处理求助' : pending ? '查看求助进度' : '查看求助记录' }}
          <el-icon aria-hidden="true"><i-ep-ArrowDown /></el-icon>
        </RouterLink>
      </header>
      <div class="today-grid">
        <RouterLink to="/family/health">
          <span>
            <el-icon aria-hidden="true"><i-ep-TrendCharts /></el-icon>
            最近测量
          </span>
          <strong>{{ formatHealth(insight.latestHealth) }}</strong>
          <small>
            {{
              insight.latestHealth?.recordDate
                ? formatDate(insight.latestHealth.recordDate)
                : '查看健康趋势'
            }}
          </small>
        </RouterLink>
        <RouterLink to="/family/care#medicine">
          <span>
            <el-icon aria-hidden="true"><i-ep-Bell /></el-icon>
            今日用药
          </span>
          <strong>
            {{
              Number.isInteger(insight.reminderCount)
                ? `${insight.reminderCount} 项待确认`
                : '暂无用药信息'
            }}
          </strong>
          <small>查看用药提醒</small>
        </RouterLink>
      </div>
      <div class="status-actions">
        <a v-if="phone" class="family-inline-link mobile-call" :href="'tel:' + phone">
          <el-icon aria-hidden="true"><i-ep-Phone /></el-icon>
          致电{{ name }}
        </a>
        <button type="button" class="refresh" @click="$emit('refresh')">刷新近况</button>
      </div>
    </template>
  </section>
</template>
<script setup>
import { computed } from 'vue'
import { helpBreakdown, helpStage } from '@/utils/helpProgress'
import { formatDate, formatHealth, formatClock } from '../presentation'
const props = defineProps({
  insight: { type: Object, default: null },
  name: { type: String, required: true },
  phone: { type: String, default: '' },
  busy: Boolean,
  error: { type: String, default: '' }
})
defineEmits(['refresh'])
const pending = computed(() => props.insight?.pendingHelpCount)
const urgent = computed(
  () => pending.value > 0 && ['unclaimed', 'unknown'].includes(helpStage(props.insight))
)
const checkin = computed(() => formatClock(props.insight?.checkinTime))
</script>
<style scoped>
.status-card.family-panel {
  display: flex;
  flex-direction: column;
  justify-content: center;
  padding-bottom: 14px;
  background: linear-gradient(118deg, #e9f5ed 0%, #f7fbf5 62%, #faf7e9 100%);
  border-color: #cfe4d4;
}
.status-card.urgent {
  background: linear-gradient(118deg, #fff1dd, #fffaf3);
  border-color: #edcf9e;
}
header {
  display: flex;
  align-items: center;
  gap: 17px;
}
header > div {
  flex: 1;
  min-width: 0;
}
.status-symbol {
  display: grid;
  place-items: center;
  border-radius: 50%;
  width: 58px;
  height: 58px;
  color: white;
  background: var(--ds-accent);
  font-size: 31px;
  flex: none;
}
.status-card h2 {
  margin: 0;
  font-size: clamp(24px, 2.5vw, 30px);
  line-height: 1.4;
  font-weight: 750;
}
.status-card p {
  text-wrap: pretty;
  margin: 5px 0 0;
  color: var(--ds-muted);
}
.urgent .status-symbol,
.status-card .family-action.help-link {
  background: #93451a;
}
.status-card .family-action.help-link:hover {
  background: #71300b;
}
.urgent h2 {
  color: #853612;
}
header a,
.mobile-call {
  overflow-wrap: anywhere;
  white-space: normal;
}
header a .el-icon {
  transform: rotate(-90deg);
}
.today-grid {
  display: grid;
  grid-template-columns: 1.3fr 1fr;
  margin-top: 22px;
  border-radius: 16px;
  background: rgb(255 255 255 / 79%);
}
.today-grid a {
  display: grid;
  align-content: start;
  gap: 6px;
  color: var(--ds-text);
  padding: 17px 21px;
  min-width: 0;
  text-decoration: none;
}
.today-grid a + a {
  border-left: 1px solid var(--ds-line);
}
.today-grid span {
  display: flex;
  gap: 7px;
  align-items: center;
  color: var(--ds-muted);
}
.today-grid span .el-icon {
  color: var(--ds-accent);
  font-size: 19px;
}
.today-grid strong {
  font-size: clamp(18px, 1.65vw, 22px);
  overflow-wrap: anywhere;
  line-height: 1.4;
  font-variant-numeric: tabular-nums;
}
.today-grid small {
  font-size: 16px;
  color: var(--ds-muted);
}
.today-grid a:hover strong {
  color: var(--ds-accent);
  text-decoration: underline;
  text-underline-offset: 4px;
}
.status-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: space-between;
  padding-top: 4px;
}
.status-actions .family-inline-link.mobile-call {
  display: none;
}
.refresh {
  margin-left: auto;
  color: var(--ds-accent-hover);
  background: none;
  min-height: 44px;
  padding: 6px;
  font-weight: 650;
  cursor: pointer;
}
.status-error {
  padding: 15px 0;
}
.status-error > div {
  display: flex;
  align-items: center;
  gap: 18px;
  flex-wrap: wrap;
  margin-top: 15px;
}
@media (max-width: 950px) {
  .status-actions .family-inline-link.mobile-call {
    display: inline-flex;
  }
}
@media (max-width: 640px) {
  header {
    display: grid;
    grid-template-columns: auto minmax(0, 1fr);
    gap: 10px 12px;
  }
  .status-symbol {
    width: 44px;
    height: 44px;
    font-size: 25px;
  }
  header a {
    grid-column: 1/-1;
    justify-self: stretch;
  }
  .today-grid {
    margin-top: 10px;
    grid-template-columns: 1fr;
  }
  .today-grid a {
    grid-template-columns: minmax(0, 1fr) auto;
    padding: 12px 14px;
    gap: 4px;
  }
  .today-grid strong {
    grid-column: 1/-1;
  }
  .today-grid small {
    grid-column: 2;
    grid-row: 1;
    align-self: center;
  }
  .today-grid a + a {
    border-left: 0;
    border-top: 1px solid var(--ds-line);
  }
}
</style>
