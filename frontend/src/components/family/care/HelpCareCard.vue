<template>
  <section class="family-panel help-card" aria-labelledby="help-heading" tabindex="-1">
    <header class="family-panel-heading">
      <h2 id="help-heading">
        <el-icon aria-hidden="true"><i-ep-Bell /></el-icon>
        家人求助
      </h2>
      <div class="help-actions">
        <a v-if="phone" :href="'tel:' + phone" class="family-inline-link">
          <el-icon aria-hidden="true"><i-ep-Phone /></el-icon>
          致电{{ elder.name || '家人' }}
        </a>
        <el-button :disabled="!!actionId" :loading="loading" @click="load()">刷新</el-button>
      </div>
    </header>

    <div v-if="loading" aria-busy="true"><el-skeleton :rows="2" animated /></div>
    <div v-else-if="error" class="family-alert" role="alert">
      {{ error }}
      <el-button @click="load()">重新加载</el-button>
    </div>
    <template v-else>
      <div v-if="pending.length" class="help-pending" :class="{ waiting: summary.unclaimedCount }">
        <h3>
          <el-icon aria-hidden="true">
            <i-ep-Warning v-if="summary.unclaimedCount" />
            <i-ep-Clock v-else />
          </el-icon>
          {{ helpBreakdown(summary) }}
        </h3>
        <p>
          <template v-if="summary.unclaimedCount">
            请尽快联系{{ elder.name || '家人' }}。站内求助不会自动拨号或发送短信。
          </template>
          <template v-else-if="summary.claimedCount">
            接手的家人请在联系到本人后点「确认已联系」。
          </template>
          <template v-else>已联系到本人。事情办妥后，请接手的家人点「标记处理完成」。</template>
        </p>
        <ul class="help-card__list">
          <li v-for="log in pending" :key="log.id">
            <time :datetime="log.createTime">{{ formatDate(log.createTime) }} 发起</time>
            <strong v-if="!log.claimedBy">等待接手</strong>
            <HelpProgress :log="log" />
            <div v-if="!log.claimedBy || log.claimedBy === me" class="progress-actions">
              <el-button
                v-if="!log.claimedBy"
                type="primary"
                :disabled="!!actionId"
                @click="change(log, 'claim')"
              >
                我来处理
              </el-button>
              <el-button
                v-else-if="!log.contactedAt"
                type="primary"
                :disabled="!!actionId"
                @click="change(log, 'contact')"
              >
                确认已联系
              </el-button>
              <el-button
                v-if="log.claimedBy"
                :disabled="!!actionId"
                @click="change(log, 'release')"
              >
                请其他家人接手
              </el-button>
              <el-button
                :type="log.contactedAt ? 'primary' : 'default'"
                :disabled="!!actionId"
                @click="change(log, 'done')"
              >
                标记处理完成
              </el-button>
            </div>
          </li>
        </ul>
      </div>
      <p v-else class="help-empty" role="status">
        <el-icon aria-hidden="true"><i-ep-CircleCheck /></el-icon>
        暂无待处理的站内求助
      </p>
      <details v-if="completed.length">
        <summary>已处理的求助（{{ completed.length }}）</summary>
        <ul class="help-card__list">
          <li v-for="log in completed" :key="log.id">
            <time :datetime="log.createTime">{{ formatDate(log.createTime) }} 发起</time>
            <span>已处理</span>
            <HelpProgress :log="log" />
          </li>
        </ul>
      </details>
    </template>
  </section>
</template>

<script setup>
import { useFamilyEvents } from '@/composables/useFamilyEvents'
import { computed, ref, watch, onBeforeUnmount } from 'vue'
import { helpBreakdown, summarizeHelpLogs } from '@/utils/helpProgress'
import { getHelpLogs, updateHelpLogStatus, updateHelpProgress } from '@/api/safety'
import HelpProgress from '../HelpProgress.vue'
import { confirmDialog, message } from '@/utils/feedback'
import { dialablePhone, formatDate } from '../presentation'

const props = defineProps({ elder: { type: Object, required: true } })
const phone = computed(() => dialablePhone(props.elder.phone))
const options = { skipLoading: true, skipErrorMessage: true }
const logs = ref([])
const loading = ref(false)
const actionId = ref(null)
const error = ref('')
const summary = computed(() => summarizeHelpLogs(logs.value))
const priority = (row) => (!row.claimedBy ? 0 : row.contactedAt ? 2 : 1)
const pending = computed(() =>
  logs.value.filter((row) => row.status === 'pending').sort((a, b) => priority(a) - priority(b))
)
const completed = computed(() => logs.value.filter((row) => row.status === 'DONE'))
const session = localStorage.getItem('authToken')
const me = Number(localStorage.getItem('userId'))
let scope = new AbortController()
let version = 0
const current = (signal) => !signal.aborted && session === localStorage.getItem('authToken')

let confirmScope, expectedRevision
let writing = false
let refreshTimer
let latestRead

function load(background = false) {
  clearTimeout(refreshTimer)
  refreshTimer = null
  latestRead = readLogs(background)
  return latestRead
}

async function readLogs(background) {
  const { signal } = scope
  const id = props.elder.id
  const request = ++version
  if (!current(signal)) return
  if (!background) {
    logs.value = []
    error.value = ''
    loading.value = true
  }
  try {
    const data = await getHelpLogs(id, options)
    if (!current(signal) || request !== version) return
    if (
      !Array.isArray(data) ||
      data.some(
        (item) => item.userId !== id || !item.id || !['pending', 'DONE'].includes(item.status)
      )
    ) {
      throw new Error('求助记录信息不完整')
    }
    logs.value = [...data].sort((a, b) => new Date(b.createTime) - new Date(a.createTime))
    error.value = ''
    if (confirmScope && !isPending(actionId.value)) confirmScope.abort()
  } catch {
    if (!current(signal) || request !== version) return
    confirmScope?.abort()
    logs.value = []
    error.value = '无法读取求助记录，请重试。'
  } finally {
    if (current(signal) && request === version) loading.value = false
  }
}

function isPending(id) {
  return pending.value.some(
    (row) =>
      row.id === id && row.revision === expectedRevision && (!row.claimedBy || row.claimedBy === me)
  )
}

function scheduleRead() {
  clearTimeout(refreshTimer)
  refreshTimer = setTimeout(() => void load(true), 80)
}

useFamilyEvents(['help', 'sync'], (event) => {
  if (!current(scope.signal) || writing) return
  if (event.type === 'sync' || event.elderId === props.elder.id) scheduleRead()
})

async function change(log, action) {
  const { signal } = scope
  if (actionId.value || loading.value || !current(signal)) return
  expectedRevision = log.revision
  if (!isPending(log.id)) return
  actionId.value = log.id
  confirmScope = new AbortController()
  const target = (props.elder.name || '家人') + ' ' + formatDate(log.createTime) + ' 发起的求助'
  const [title, prompt, confirm] = {
    claim: ['接手求助', '接手' + target + '？请尽快联系对方，其他家人会看到您已接手。', '确认接手'],
    contact: [
      '确认已联系',
      '已就' + target + '与本人取得联系吗？仅拨出电话不代表已联系。',
      '已取得联系'
    ],
    release: [
      '请其他家人接手',
      '不再由您处理' +
        target +
        '吗？这条求助将重新等待接手，原有记录会保留。请先和家人说好，确保有人跟进。',
      '确认交回'
    ],
    done: [
      '确认处理完成',
      log.contactedAt
        ? '确认已处理完' + target + '吗？'
        : '已与本人取得联系并处理完' + target + '吗？确认后会同时记录已联系和已完成。',
      '已处理'
    ]
  }[action]
  try {
    await confirmDialog(prompt, title, {
      signal: confirmScope.signal,
      confirmButtonText: confirm,
      cancelButtonText: '取消'
    })
    if (!current(signal)) return
    if (refreshTimer != null) {
      clearTimeout(refreshTimer)
      refreshTimer = null
      await load(true)
    } else await latestRead
    if (!current(signal) || !isPending(log.id) || error.value) return
    confirmScope = null
    writing = true
    version++
    if (action === 'done')
      await updateHelpLogStatus(log.id, { status: 'DONE', revision: log.revision }, options)
    else await updateHelpProgress(log.id, action, log.revision, options)
    if (!current(signal)) return
    message.success(
      {
        claim: '您已接手，请尽快联系本人',
        contact: '已记录取得联系，办妥后请标记处理完成',
        release: '这条求助正在等待家人接手',
        done: '已标记处理完成'
      }[action]
    )
    writing = false
    await load(true)
  } catch (reason) {
    if (reason !== 'cancel' && current(signal)) {
      message.error(
        reason.response?.status === 409 ? reason.message : '未能确认处理结果，正在重新读取记录。'
      )
      writing = false
      await load()
    }
  } finally {
    if (current(signal)) {
      confirmScope = null
      writing = false
      actionId.value = null
    }
  }
}

function clearScope() {
  scope.abort()
  confirmScope?.abort()
  confirmScope = null
  writing = false
  clearTimeout(refreshTimer)
  refreshTimer = null
}

watch(
  () => props.elder.id,
  () => {
    clearScope()
    scope = new AbortController()
    actionId.value = null
    void load()
  },
  { immediate: true, flush: 'sync' }
)
onBeforeUnmount(clearScope)
</script>

<style scoped>
.help-actions,
.help-empty,
.help-pending h3 {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  margin: 0;
}
.help-actions {
  gap: 20px;
  overflow-wrap: anywhere;
}
.progress-actions {
  display: flex;
  width: 100%;
  flex-wrap: wrap;
  gap: 8px;
}
.progress-actions .el-button {
  margin: 0;
  min-height: 46px;
  font-size: 16px;
}
.help-empty {
  color: var(--ds-muted);
  padding-block: 4px;
}
.help-empty .el-icon {
  font-size: 22px;
  color: var(--ds-accent);
}
.help-pending {
  color: var(--ds-ink);
  background: #f4f8f5;
  border: 1px solid var(--ds-line);
  border-radius: 16px;
  padding: clamp(14px, 2vw, 21px);
}
.help-pending.waiting {
  color: #774217;
  background: #fff5e4;
  border-color: #f1d7b1;
}
.help-pending h3 {
  font-size: 21px;
  font-weight: 750;
}
.help-pending p {
  margin: 6px 0 14px;
  overflow-wrap: anywhere;
}
.help-card__list {
  margin: 0;
  padding: 0;
  list-style: none;
}
.help-card__list li {
  display: flex;
  justify-content: space-between;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
  padding: 13px 0;
  border-top: 1px solid var(--ds-line);
}
.help-card__list li:last-child {
  padding-bottom: 0;
}
.waiting .help-card__list li {
  border-color: #edd6b7;
}
.help-pending .help-card__list li {
  font-weight: 700;
  font-size: 17px;
}
details {
  margin-top: 16px;
  border-top: 1px solid var(--ds-line);
}
summary {
  cursor: pointer;
  padding-top: 14px;
  min-height: 46px;
  font-size: 16px;
  font-weight: 700;
  color: var(--ds-accent-hover);
}
details[open] summary {
  margin-bottom: 10px;
}
@media (max-width: 500px) {
  .help-pending .el-button {
    width: 100%;
  }
}
</style>
