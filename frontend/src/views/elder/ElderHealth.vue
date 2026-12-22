<template>
  <div class="elder-page health">
    <h1>健康记录</h1>
    <WeeklyReport id="weekly" :elder-id="userId" />
    <ElderHealthSection :user-id="userId" elder-mode class="surface" />
    <section class="surface">
      <div class="section-heading">
        <h2>今日生活记录</h2>
        <el-button text type="primary" :loading="loading" @click="load">刷新</el-button>
      </div>
      <p v-if="error" role="alert">暂时无法获取记录，请重试。</p>
      <div class="life">
        <button v-for="item in items" :key="item.key" type="button" @click="selected = item.key">
          <el-icon><component :is="item.icon" /></el-icon>
          <span>{{ item.label }}</span>
          <strong>
            {{ loading ? '读取中…' : error ? '查看记录' : snapshotText(item.key, snapshot) }}
          </strong>
          <small>
            查看与记录
            <el-icon><ArrowRight /></el-icon>
          </small>
        </button>
      </div>
    </section>
    <el-dialog
      :model-value="!!selected"
      :title="(active?.label || '生活') + '记录'"
      width="min(94vw, 740px)"
      destroy-on-close
      @close="closeCard"
    >
      <component :is="active.card" v-if="active" :elder-id="userId" editable @saved="load" />
    </el-dialog>
  </div>
</template>
<script setup>
import { onMounted, ref, computed } from 'vue'
import { Moon, FirstAidKit, Odometer, TrendCharts, ArrowRight } from '@element-plus/icons-vue'
import { getFamilyElderInsight } from '@/api/family'
import { useFamilyEvents } from '@/composables/useFamilyEvents'
import { snapshotText } from '@/utils/day'
import ElderHealthSection from '@/components/elder/health/ElderHealthSection.vue'
import WeeklyReport from '@/components/report/WeeklyReport.vue'
import SleepLogCard from '@/components/elder/health/records/SleepLogCard.vue'
import ExerciseStepsCard from '@/components/elder/health/records/ExerciseStepsCard.vue'
import WeightLogCard from '@/components/elder/health/records/WeightLogCard.vue'
import Spo2LogCard from '@/components/elder/health/records/Spo2LogCard.vue'
const items = [
  { key: 'sleepMinutes', icon: Moon, label: '睡眠', card: SleepLogCard },
  { key: 'steps', icon: TrendCharts, label: '运动', card: ExerciseStepsCard },
  { key: 'weightKg', icon: Odometer, label: '体重', card: WeightLogCard },
  { key: 'spo2', icon: FirstAidKit, label: '血氧', card: Spo2LogCard }
]
const userId = Number(localStorage.getItem('userId'))
const selected = ref(''),
  snapshot = ref({}),
  error = ref(false),
  loading = ref(false)
const active = computed(() => items.find((i) => i.key === selected.value))
function closeCard() {
  selected.value = ''
  load()
}
let version = 0
async function load() {
  const current = ++version
  loading.value = true
  error.value = false
  try {
    const data = await getFamilyElderInsight(userId, { skipLoading: true, skipErrorMessage: true })
    if (current === version) snapshot.value = data.dailySnapshot || {}
  } catch {
    if (current === version) error.value = true
  } finally {
    if (current === version) loading.value = false
  }
}
onMounted(load)
useFamilyEvents(['sync'], ({ dayChanged }) => {
  if (dayChanged) return load()
})
</script>
<style scoped>
.health {
  display: grid;
  gap: 22px;
  grid-template-columns: minmax(0, 1fr);
}
.section-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
}
.life {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
}
.life button {
  display: grid;
  grid-template-columns: 32px 1fr;
  align-items: center;
  gap: 9px 3px;
  text-align: left;
  border: 1px solid var(--ds-line);
  background: #f6faf6;
  border-radius: 17px;
  padding: 20px;
  color: var(--ds-ink);
}
.life button:hover {
  border-color: var(--ds-accent);
}
.life button > .el-icon {
  font-size: 24px;
  color: var(--ds-accent);
}
.life strong,
.life small {
  grid-column: 1/-1;
}
.life strong {
  font-size: 21px;
}
.life small {
  font-size: 16px;
  color: var(--ds-accent);
  display: flex;
  align-items: center;
  gap: 5px;
}
@media (max-width: 760px) {
  .health {
    gap: 16px;
  }
  .life {
    grid-template-columns: 1fr 1fr;
    gap: 10px;
  }
  .life button {
    padding: 14px 10px;
  }
  .life strong {
    font-size: 17px;
  }
}
</style>
