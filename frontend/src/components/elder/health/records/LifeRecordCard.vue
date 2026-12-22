<template>
  <el-card class="life-record" shadow="never">
    <div class="record-date">
      <label>
        <span>记录日期</span>
        <input v-model="date" type="date" :max="today" :disabled="saving" />
      </label>
      <el-button v-if="date !== today" :disabled="saving" @click="date = dayKey()">
        回到今天
      </el-button>
    </div>
    <p v-if="state === 'invalid'" class="issue" role="alert">请选择今天或之前的日期。</p>
    <p v-else-if="state === 'loading'" class="notice" role="status">正在读取记录…</p>
    <div v-else-if="state === 'error'" role="alert" class="issue">
      <p>暂时无法读取记录，请重试。</p>
      <el-button type="primary" @click="load">重新读取</el-button>
    </div>
    <template v-else>
      <div class="notice" role="status">
        <el-icon aria-hidden="true">
          <CircleCheck v-if="selected" />
          <Calendar v-else />
        </el-icon>
        <div>
          <strong v-if="selected">已记录 {{ snapshotText(kind, selected) }}</strong>
          <strong v-else>这一天还没有记录</strong>
          <p v-if="selected && editable">保存后将更新这一天的记录。</p>
        </div>
      </div>
      <form v-if="editable" novalidate @submit.prevent="save" @input="problem = ''">
        <fieldset :disabled="saving">
          <template v-if="kind === 'sleepMinutes'">
            <div>
              <p class="label">睡眠时长</p>
              <div class="pair">
                <label class="measurement">
                  <input
                    :value="draft.hours"
                    type="number"
                    role="spinbutton"
                    aria-label="睡眠小时"
                    min="0"
                    max="24"
                    inputmode="numeric"
                    @input="draft.hours = $event.target.value"
                  />
                  <span>小时</span>
                </label>
                <label class="measurement">
                  <input
                    :value="draft.minutes"
                    type="number"
                    role="spinbutton"
                    aria-label="睡眠分钟"
                    min="0"
                    max="59"
                    inputmode="numeric"
                    @input="draft.minutes = $event.target.value"
                  />
                  <span>分钟</span>
                </label>
              </div>
            </div>
            <div class="pair">
              <label>
                <span>睡眠感受</span>
                <select v-model="draft.quality">
                  <option value="">选填</option>
                  <option v-for="rating in [5, 4, 3, 2, 1]" :key="rating" :value="rating">
                    {{ sleepRatings[rating - 1] }}
                  </option>
                </select>
              </label>
              <label>
                <span>夜醒次数</span>
                <span class="measurement">
                  <input
                    :value="draft.wakeTimes"
                    type="number"
                    role="spinbutton"
                    min="0"
                    max="30"
                    inputmode="numeric"
                    placeholder="选填"
                    @input="draft.wakeTimes = $event.target.value"
                  />
                  <span>次</span>
                </span>
              </label>
            </div>
          </template>
          <label v-else>
            <span>{{ metric.label }}</span>
            <span class="measurement">
              <input
                type="number"
                role="spinbutton"
                :value="draft.value"
                :inputmode="kind === 'weightKg' ? 'decimal' : 'numeric'"
                :min="metric.min"
                :max="metric.max"
                :step="kind === 'weightKg' ? 0.01 : 1"
                :placeholder="'请输入' + metric.label"
                @input="draft.value = $event.target.value"
              />
              <span>{{ metric.unit }}</span>
            </span>
          </label>
          <label>
            <span>
              备注
              <small>选填</small>
            </span>
            <textarea
              v-model="draft.note"
              rows="2"
              maxlength="200"
              placeholder="最多 200 字"
            ></textarea>
          </label>
          <p v-if="problem" class="issue" role="alert">{{ problem }}</p>
          <el-button type="primary" native-type="submit" :loading="saving">保存</el-button>
        </fieldset>
      </form>
      <section class="history">
        <header>
          <h3>记录明细</h3>
          <div role="group" aria-label="显示天数">
            <button
              v-for="n in [7, 30]"
              :key="n"
              :aria-pressed="days === n"
              type="button"
              @click="days = n"
            >
              {{ n }} 天
            </button>
          </div>
        </header>
        <p>{{ historyPeriod.startDate }} 至 {{ date }}</p>
        <ul v-if="history.length">
          <li v-for="row in history" :key="row.logDate" :class="metric.prefix + '-recent-item'">
            <time :datetime="row.logDate">{{ row.logDate }}</time>
            <strong>{{ snapshotText(kind, row) }}</strong>
            <p v-if="row.quality || row.wakeTimes != null">
              <span v-if="row.quality">感受{{ sleepRatings[row.quality - 1] }}</span>
              <span v-if="row.wakeTimes != null">夜醒 {{ row.wakeTimes }} 次</span>
            </p>
            <p v-if="row.note">{{ row.note }}</p>
          </li>
        </ul>
        <p v-else class="empty">这段时间暂无记录</p>
      </section>
    </template>
  </el-card>
</template>

<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { Calendar, CircleCheck } from '@element-plus/icons-vue'
import { message } from '@/utils/feedback'
import { useCurrentDay } from '@/composables/useFamilyEvents'
import { dayKey, snapshotText } from '@/utils/day'
import {
  metrics,
  sleepRatings,
  recordPeriod,
  recordDraft,
  recordPayload,
  normalizeRecords
} from './lifeRecords'

const props = defineProps({
  kind: { type: String, required: true },
  elderId: { type: [Number, String], required: true },
  editable: Boolean,
  read: { type: Function, required: true },
  write: { type: Function, required: true }
})
const emit = defineEmits(['saved'])
const metric = computed(() => metrics[props.kind])
const today = useCurrentDay()
const date = ref(dayKey())
const days = ref(7)
const records = ref([])
const state = ref('loading')
const saving = ref(false)
const problem = ref('')
const draft = ref({})
const selected = computed(() => records.value.find((row) => row.logDate === date.value))
const historyPeriod = computed(() => recordPeriod(date.value, days.value))
const history = computed(() =>
  records.value.filter((row) => row.logDate >= historyPeriod.value.startDate)
)
const config = { skipLoading: true, skipErrorMessage: true }
let version = 0

async function load() {
  const token = ++version
  const period = recordPeriod(date.value)
  const { elderId, kind } = props
  records.value = []
  draft.value = {}
  problem.value = ''
  saving.value = false
  if (!period) {
    state.value = 'invalid'
    return
  }
  if (!Number.isSafeInteger(Number(elderId)) || Number(elderId) < 1) {
    state.value = 'error'
    return
  }
  state.value = 'loading'
  try {
    const rows = await props.read(elderId, { ...config, params: period })
    if (token !== version) return
    records.value = normalizeRecords(rows, elderId, kind, period)
    draft.value = recordDraft(kind, selected.value)
    state.value = 'ready'
  } catch {
    if (token === version) state.value = 'error'
  }
}

async function save(event) {
  if (!props.editable || state.value !== 'ready' || saving.value) return
  const token = version
  const { kind, elderId } = props
  problem.value = ''
  let payload
  try {
    if (Array.from(event.currentTarget.elements).some((el) => el.validity?.badInput))
      throw new Error('请检查填写的数字')
    payload = recordPayload(kind, elderId, date.value, draft.value)
  } catch (error) {
    problem.value = error.message
    return
  }
  saving.value = true
  try {
    const response = await props.write(payload, config)
    if (token !== version) return
    const [row] = normalizeRecords([response], elderId, kind, recordPeriod(payload.logDate, 1))
    records.value = [row, ...records.value.filter((item) => item.logDate !== row.logDate)]
    draft.value = recordDraft(kind, row)
    emit('saved')
    message.success('记录已保存')
  } catch {
    if (token === version) problem.value = '未能确认保存结果，请检查网络后重试。'
  } finally {
    if (token === version) saving.value = false
  }
}

watch([() => props.elderId, () => props.kind, date], load, { immediate: true, flush: 'sync' })
onBeforeUnmount(() => {
  version++
})
</script>

<style scoped>
.life-record {
  color: var(--ds-ink);
  font-size: 17px;
  line-height: 1.5;
  font-variant-numeric: tabular-nums;
  --el-card-padding: clamp(14px, 3vw, 22px);
}
.life-record :deep(.el-card__body),
fieldset {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: 16px;
}
fieldset {
  border: 0;
  min-width: 0;
}
.record-date,
.notice,
.history header,
li {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}
.record-date {
  align-items: end;
}
.record-date label {
  flex: 1 1 155px;
}
label,
.label {
  display: grid;
  min-width: 0;
  gap: 6px;
  font-weight: 600;
}
.label {
  margin-bottom: 6px;
}
small,
.history p,
.notice p,
time {
  color: var(--ds-muted);
  font-size: 16px;
  font-weight: 400;
}
small {
  margin-left: 6px;
}
.notice,
.issue {
  padding: 12px 15px;
  border-radius: 14px;
  background: #edf6ef;
  color: #155c43;
}
.notice {
  flex-wrap: nowrap;
}
.notice .el-icon {
  font-size: 23px;
}
.issue {
  color: #914511;
  background: #fff5e6;
}
.issue .el-button {
  margin-top: 10px;
}
.pair {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px;
}
input,
select,
textarea {
  font: inherit;
  color: var(--ds-ink);
  font-weight: 500;
  width: 100%;
  min-width: 0;
}
input[type='date'],
select,
textarea,
.measurement {
  border-radius: 12px;
  border: 1px solid #a9bfb3;
  background: white;
  min-height: 50px;
  padding: 9px 12px;
}
.measurement,
.measurement:focus-within {
  display: flex;
  align-items: center;
  padding-block: 0;
  gap: 5px;
  color: var(--ds-muted);
  white-space: nowrap;
}
input[type='number'] {
  border: none;
  appearance: textfield;
  background: transparent;
  height: 48px;
  font-size: 19px;
  outline: none;
}
input[type='number']::-webkit-inner-spin-button {
  appearance: none;
}
input::placeholder,
textarea::placeholder {
  color: #667e71;
  font-size: 16px;
}
textarea {
  resize: vertical;
}
.measurement:focus-within,
input[type='date']:focus-visible,
select:focus-visible,
textarea:focus-visible {
  border-color: var(--ds-accent);
  outline: 3px solid #1b70532b;
}
fieldset > .el-button {
  width: 100%;
  min-height: 50px;
  font-size: 18px;
}
.history {
  padding-top: 16px;
  border-top: 1px solid var(--ds-line);
}
.history header,
li {
  justify-content: space-between;
}
.history header {
  margin-bottom: 6px;
}
.history header div {
  display: flex;
  padding: 3px;
  background: #f1f6f2;
  border-radius: 13px;
}
.history button {
  color: var(--ds-muted);
  background: none;
  font: inherit;
  font-size: 16px;
  font-weight: 600;
  border: 0;
  min-height: 44px;
  min-width: 64px;
  border-radius: 11px;
}
.history button[aria-pressed='true'] {
  color: white;
  background: var(--ds-accent);
}
li {
  padding-block: 13px;
  row-gap: 3px;
  border-bottom: 1px solid var(--ds-line);
}
li:last-child {
  border-bottom: 0;
  padding-bottom: 0;
}
li strong {
  font-size: 18px;
  color: var(--ds-accent);
}
li p {
  flex-basis: 100%;
  overflow-wrap: anywhere;
  white-space: pre-line;
}
li p span + span {
  margin-left: 12px;
}
.empty {
  padding-top: 14px;
}
@media (max-width: 480px) {
  .pair {
    gap: 9px;
  }
  .measurement {
    padding-inline: 8px;
  }
  .history button {
    min-width: 57px;
  }
  .record-date .el-button {
    padding-inline: 8px;
  }
}
</style>
