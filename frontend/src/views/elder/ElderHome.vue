<template>
  <div class="elder-home">
    <ElderGreeting :now="now" :weather="weather" />
    <p v-if="bindError" class="notice" role="alert">
      家庭信息读取不完整
      <button @click="loadFamily">重试</button>
    </p>
    <router-link v-if="pending" class="notice" to="/elder/profile#incoming">
      您有 {{ pending }} 条家庭绑定申请，去确认
      <el-icon><ArrowRight /></el-icon>
    </router-link>
    <section v-if="familyCount === 0" class="connect-family" aria-label="家庭绑定">
      <el-icon class="family-icon" aria-hidden="true"><User /></el-icon>
      <div>
        <h2>{{ sentCount ? '已发出绑定申请' : '您还没有绑定家人' }}</h2>
        <router-link v-if="sentCount" to="/elder/profile#outgoing">
          等待对方确认，查看或撤回申请
          <el-icon><ArrowRight /></el-icon>
        </router-link>
        <p v-else>绑定后，子女能查看您的健康记录、平安消息和求助，也能帮您设置用药提醒。</p>
      </div>
      <button class="bind-family" @click="bindVisible = true">
        <el-icon aria-hidden="true"><Plus /></el-icon>
        绑定家人
      </button>
    </section>
    <BindingDialog v-model="bindVisible" as-elder @sent="loadFamily" />
    <div class="principal">
      <button class="checkin" :disabled="busy || checked || checking" @click="record('checkin')">
        <el-icon><CircleCheck /></el-icon>
        <span>
          <strong>{{ checked ? '已报平安' : '报平安' }}</strong>
          <small>
            {{ checkLabel }}
          </small>
        </span>
      </button>
      <button
        class="help"
        :disabled="busy"
        @click="showProgress ? router.push('/elder/service#progress') : record('help')"
      >
        <el-icon><Bell /></el-icon>
        <span>
          <strong>{{ showProgress ? '查看求助进度' : '站内求助' }}</strong>
          <small aria-live="polite">{{ helpLabel }}</small>
        </span>
      </button>
    </div>
    <div v-if="showProgress" class="notice progress-note">
      <span>紧急时请直接打电话。</span>
      <button class="ask-again" :disabled="busy" @click="record('help')">再次求助</button>
    </div>
    <p v-if="statusError" role="alert">
      报平安状态读取失败。
      <button @click="status">重新读取</button>
    </p>
    <div class="shortcuts">
      <router-link to="/elder/service#medicine">
        <el-icon><FirstAidKit /></el-icon>
        用药提醒
      </router-link>
      <router-link to="/elder/health">
        <el-icon><Notebook /></el-icon>
        健康记录
      </router-link>
      <router-link to="/elder/service#contacts">
        <el-icon><Phone /></el-icon>
        紧急联络
      </router-link>
    </div>
    <div class="dashboard" :class="{ simple: uiMode.elderSimpleHome }">
      <section class="surface agenda">
        <header>
          <h2>今天的安排</h2>
          <router-link to="/elder/service#schedule">
            管理日程
            <el-icon><ArrowRight /></el-icon>
          </router-link>
        </header>
        <p v-if="loading" role="status">正在读取安排…</p>
        <p v-else-if="failed" role="alert">
          未能读取全部安排。
          <button @click="loadAgenda">重新加载</button>
        </p>
        <p v-else-if="!items.length" class="quiet">今天没有待办，可以在日常安排里添加提醒。</p>
        <router-link
          v-for="item in items.slice(0, showAll ? items.length : 4)"
          :key="item.key"
          class="task"
          :to="{ path: '/elder/service', query: { task: item.key }, hash: '#' + item.section }"
        >
          <time>{{ item.time || '全天' }}</time>
          <div>
            <strong>{{ item.title }}</strong>
            <small>{{ item.detail }}</small>
          </div>
          <el-icon><ArrowRight /></el-icon>
        </router-link>
        <button v-if="items.length > 4" @click="showAll = !showAll">
          {{ showAll ? '收起' : '查看全部 ' + items.length + ' 项' }}
        </button>
      </section>
      <section v-if="!uiMode.elderSimpleHome" class="surface">
        <header>
          <h2>今日记录</h2>
          <router-link to="/elder/health">
            去记录
            <el-icon><ArrowRight /></el-icon>
          </router-link>
        </header>
        <p v-if="snapshotError" role="alert">
          生活记录暂时无法读取
          <button @click="life">重试</button>
        </p>
        <dl v-else>
          <div v-for="(label, key) in labels" :key="key">
            <dt>{{ label }}</dt>
            <dd>{{ snapshot ? snapshotText(key, snapshot) : '读取中…' }}</dd>
          </div>
        </dl>
      </section>
    </div>
    <section v-if="!uiMode.elderSimpleHome" id="messages">
      <FamilyMessageBoard v-if="familyCount" :elder-id="userId" />
      <router-link v-else-if="!bindError" class="notice" to="/elder/profile">
        查看家人与绑定申请
        <el-icon><ArrowRight /></el-icon>
      </router-link>
    </section>
    <details v-else id="messages" class="surface" :open="$route.hash === '#messages'">
      <summary>家庭留言板</summary>
      <FamilyMessageBoard v-if="familyCount" :elder-id="userId" />
      <router-link v-else-if="!bindError" to="/elder/profile">查看家人与绑定申请</router-link>
    </details>
  </div>
</template>
<script setup>
import { computed, onMounted, onBeforeUnmount, ref } from 'vue'
import { useRouter } from 'vue-router'
import { helpStage, summarizeHelpLogs } from '@/utils/helpProgress'
import {
  CircleCheck,
  FirstAidKit,
  Phone,
  ArrowRight,
  Notebook,
  Bell,
  Plus,
  User
} from '@element-plus/icons-vue'
import { getReminders } from '@/api/reminder'
import { getTodaySchedules } from '@/api/schedule'
import { getCurrentWeather, getTodayCheckinStatus, getHelpLogs } from '@/api/safety'
import { getFamilyElderInsight, getPendingBindForElder, getMyFamily } from '@/api/family'
import { getOutgoingRequests } from '@/api/relationships'
import { useFamilyEvents } from '@/composables/useFamilyEvents'
import { useSafetyActions } from '@/composables/useSafetyActions'
import { dayKey, snapshotText, shortTime } from '@/utils/day'
import { todayAgenda } from '@/utils/agenda'
import { uiMode } from '@/utils/uiTools'
import ElderGreeting from '@/components/elder/home/ElderGreeting.vue'
import BindingDialog from '@/components/family/BindingDialog.vue'
import FamilyMessageBoard from '@/components/family/FamilyMessageBoard.vue'
const userId = Number(localStorage.getItem('userId'))
const config = { skipLoading: true, skipErrorMessage: true }
const { busy, send } = useSafetyActions()
const now = ref(new Date()),
  weather = ref(null),
  pending = ref(0),
  familyCount = ref(null),
  sentCount = ref(0),
  bindVisible = ref(false)
const checked = ref(false),
  checkTime = ref(''),
  checking = ref(true),
  statusError = ref(false)
const items = ref([]),
  loading = ref(true),
  failed = ref(false),
  showAll = ref(false)
const labels = { sleepMinutes: '睡眠', steps: '运动', weightKg: '体重', spo2: '血氧' }
const snapshot = ref(null),
  snapshotError = ref(false)
const router = useRouter()
const checkLabel = computed(() => {
  if (checking.value) return '正在读取…'
  if (statusError.value) return '暂时无法核对'
  const time = checkTime.value ? checkTime.value + ' ' : ''
  if (familyCount.value === null || bindError.value)
    return checked.value ? time + '已记录' : '记录今天的平安'
  if (checked.value) return time + (familyCount.value ? '家人可查看' : '仅自己可见')
  return familyCount.value ? '告诉家人我很好' : '仅自己可见'
})
const helpState = ref('loading')
const showProgress = computed(
  () =>
    familyCount.value !== 0 &&
    ['unclaimed', 'claimed', 'contacted', 'unknown', 'done'].includes(helpState.value)
)
const helpLabel = computed(() => {
  if (familyCount.value === 0) return '尚未绑定家人'
  return (
    {
      loading: '正在读取…',
      unclaimed: '等待家人接手',
      claimed: '家人已接手',
      contacted: '已联系，处理中',
      done: '家人已处理完成',
      unknown: '查看最新记录',
      failed: '进度暂不可用'
    }[helpState.value] || (familyCount.value ? '请家人联系我' : '查看求助方式')
  )
})
let timer,
  statusVersion = 0,
  helpVersion = 0,
  agendaVersion = 0,
  familyVersion = 0
async function loadHelp() {
  const current = ++helpVersion
  try {
    const logs = await getHelpLogs(userId, config)
    if (current !== helpVersion) return
    const stage = helpStage(summarizeHelpLogs(logs))
    const handledToday = logs.some(
      (row) =>
        row.status === 'DONE' &&
        String(row.progress?.at(-1)?.createdAt || row.createTime).startsWith(dayKey())
    )
    helpState.value = stage === 'none' && handledToday ? 'done' : stage
  } catch {
    if (current === helpVersion) helpState.value = 'failed'
  }
}
async function status(silent = false) {
  const current = ++statusVersion
  if (silent !== true) checking.value = true
  statusError.value = false
  try {
    const data = await getTodayCheckinStatus(config)
    if (current !== statusVersion) return
    checked.value = data.hasCheckedIn === true
    checkTime.value = shortTime(data.checkinTime)
  } catch {
    if (current !== statusVersion) return
    statusError.value = true
    checked.value = false
  } finally {
    if (current === statusVersion) checking.value = false
  }
}
async function record(kind) {
  if (await send(kind)) await (kind === 'checkin' ? status() : loadHelp())
}
async function loadAgenda(silent = false) {
  const current = ++agendaVersion
  if (silent !== true) loading.value = true
  const [med, day] = await Promise.allSettled([
    getReminders(userId, config),
    getTodaySchedules(userId, config)
  ])
  if (current !== agendaVersion) return
  failed.value = [med, day].some((r) => r.status === 'rejected')
  items.value = todayAgenda(med.value || [], day.value || [])
  loading.value = false
}
async function life() {
  snapshotError.value = false
  try {
    snapshot.value = (await getFamilyElderInsight(userId, config)).dailySnapshot || {}
  } catch {
    snapshotError.value = true
  }
}
const bindError = ref(false)
async function loadFamily() {
  const current = ++familyVersion
  bindError.value = false
  const [applications, people, outgoing] = await Promise.allSettled([
    getPendingBindForElder(config),
    getMyFamily(config),
    getOutgoingRequests(config)
  ])
  if (current !== familyVersion) return
  bindError.value = [applications, people, outgoing].some((r) => r.status === 'rejected')
  if (applications.status === 'fulfilled') pending.value = applications.value.length
  if (people.status === 'fulfilled') familyCount.value = people.value.length
  if (outgoing.status === 'fulfilled') sentCount.value = outgoing.value.length
}
useFamilyEvents(['checkin', 'help', 'reminder', 'binding', 'sync'], (event) => {
  if (event.elderId && event.elderId !== userId) return
  if (event.dayChanged) {
    now.value = new Date()
    checked.value = false
    snapshot.value = null
    items.value = []
    return refresh()
  }
  const sync = event.type === 'sync'
  if (sync || event.type === 'checkin') void status(true)
  if (sync || event.type === 'help') void loadHelp()
  if (sync || event.type === 'reminder') void loadAgenda(true)
  if (sync || event.type === 'binding') void loadFamily()
})
function refresh() {
  status()
  loadHelp()
  loadAgenda()
  loadFamily()
  if (!uiMode.elderSimpleHome) {
    life()
    getCurrentWeather({ ...config, timeout: 4000 })
      .then((r) => (weather.value = r))
      .catch(() => (weather.value = null))
  }
}
onMounted(() => {
  refresh()
  timer = setInterval(() => {
    now.value = new Date()
  }, 30000)
})
onBeforeUnmount(() => clearInterval(timer))
</script>
<style scoped>
.elder-home {
  display: grid;
  gap: 22px;
}
.connect-family {
  display: flex;
  align-items: center;
  gap: 18px;
  padding: 18px 24px;
  background: #fff;
  border: 1px solid #a3cbb6;
  border-radius: 18px;
}
.connect-family .family-icon {
  flex: none;
  width: 54px;
  height: 54px;
  color: var(--ds-accent);
  background: #e4f3e9;
  border-radius: 50%;
  font-size: 29px;
}
.connect-family h2 {
  font-size: 21px;
}
.connect-family p,
.connect-family a {
  margin-top: 3px;
  font-size: 17px;
}
.connect-family p {
  color: var(--ds-muted);
}
.connect-family a {
  display: inline-flex;
  align-items: center;
  color: var(--ds-accent);
  font-weight: 600;
}
.connect-family .bind-family {
  flex: none;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 9px;
  margin-left: auto;
  padding: 12px 24px;
  min-height: 54px;
  font-size: 20px;
  font-weight: 700;
  color: white;
  background: var(--ds-accent);
  border-radius: 13px;
}
.principal,
.shortcuts,
.dashboard {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 20px;
}
.principal button {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 20px;
  text-align: left;
  padding: 22px 14px;
  border-radius: 20px;
  transition: filter 0.16s;
}
button:not(:disabled):hover,
.shortcuts a:hover,
.task:hover {
  filter: brightness(0.97);
}
.principal .el-icon {
  font-size: 38px;
}
.principal strong,
small {
  display: block;
}
.principal strong {
  font-size: 26px;
  line-height: 1.35;
}
small {
  font-size: 16px;
  margin-top: 3px;
}
.checkin {
  background: linear-gradient(115deg, #17684e, #258157);
  color: white;
  box-shadow: 0 5px 14px #19593417;
}
.help {
  background: #fff1e8;
  border: 1px solid #f3d5c3;
  color: #943f2b;
}
.shortcuts {
  grid-template-columns: repeat(3, minmax(0, 1fr));
}
.shortcuts a {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 12px;
  font-weight: 700;
  padding: 20px 4px;
  border: 1px solid var(--ds-line);
  background: #fff;
  border-radius: 16px;
}
.shortcuts .el-icon {
  font-size: 26px;
  color: var(--ds-accent);
}
.shortcuts a:nth-child(2) .el-icon {
  color: #496c9a;
}
.shortcuts a:nth-child(3) .el-icon {
  color: #996333;
}
.dashboard {
  grid-template-columns: minmax(0, 1.25fr) minmax(0, 1fr);
}
.dashboard.simple {
  grid-template-columns: 1fr;
}
.surface header,
.task,
.notice,
header a {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}
header a,
.notice,
button:not(.checkin, .help, .bind-family) {
  color: var(--ds-accent);
  min-height: 44px;
  font-size: 17px;
  font-weight: 600;
}
.notice {
  padding: 10px 20px;
  background: #e9f3eb;
  border-radius: 14px;
}
.task {
  padding: 12px 0;
  border-top: 1px solid var(--ds-line);
  gap: 22px;
}
.task div {
  flex: 1;
  overflow-wrap: anywhere;
}
.task small,
.quiet,
dt {
  color: var(--ds-muted);
}
time {
  color: var(--ds-accent);
  font-weight: 700;
  font-variant-numeric: tabular-nums;
}
dl {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 16px;
}
dt {
  font-size: 16px;
}
dd {
  font-weight: 700;
  font-size: 19px;
}
dl,
.surface header {
  padding-bottom: 10px;
}
.quiet {
  padding: 16px 0;
}
@media (max-width: 760px) {
  .elder-home {
    gap: 14px;
  }
  .connect-family {
    padding: 15px;
    gap: 12px;
    flex-wrap: wrap;
  }
  .connect-family .family-icon {
    display: none;
  }
  .connect-family h2 {
    font-size: 19px;
  }
  .connect-family p,
  .connect-family a {
    font-size: 16px;
  }
  .connect-family .bind-family {
    width: 100%;
    min-height: 48px;
    padding: 8px 16px;
  }
  .principal,
  .shortcuts,
  .dashboard {
    gap: 10px;
  }
  .dashboard {
    grid-template-columns: 1fr;
  }
  .principal button,
  .shortcuts a {
    flex-direction: column;
    gap: 5px;
    text-align: center;
    border-radius: 16px;
    padding: 15px 4px;
  }
  .principal strong {
    font-size: 22px;
  }
  .principal .el-icon {
    font-size: 30px;
  }
  .shortcuts a {
    font-size: 16px;
  }
  .shortcuts .el-icon {
    font-size: 23px;
  }
  .surface header a,
  .notice {
    font-size: 16px;
  }
}
.progress-note {
  flex-wrap: wrap;
  background: #fff1e8;
  color: #943f2b;
  gap: 4px;
}
.progress-note button.ask-again {
  color: inherit;
  text-decoration: underline;
}
.task small {
  font-size: 17px;
}
</style>
