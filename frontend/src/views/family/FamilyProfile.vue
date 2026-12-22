<template>
  <div class="family-page">
    <header class="profile-header">
      <div class="identity">
        <span aria-hidden="true">{{ userName.slice(0, 1) }}</span>
        <div>
          <p>子女账号</p>
          <h1>{{ userName }}</h1>
        </div>
      </div>
      <el-button class="bind-button" type="primary" :disabled="busy" @click="bindVisible = true">
        <el-icon aria-hidden="true"><i-ep-Plus /></el-icon>
        绑定父母
      </el-button>
    </header>
    <div class="profile-grid">
      <section id="family" tabindex="-1" class="family-panel member-panel">
        <header class="family-panel-heading">
          <h2>
            <el-icon aria-hidden="true"><i-ep-Users /></el-icon>
            已绑定的家人
          </h2>
          <el-button text :disabled="busy" @click="refresh">刷新列表</el-button>
        </header>
        <el-skeleton v-if="loading" :rows="2" animated />
        <div v-else-if="membersError" class="family-alert" role="alert">
          {{ membersError }}
          <el-button :disabled="busy" @click="refresh">重试</el-button>
        </div>
        <div v-else-if="!elders.length" class="empty-members">
          <el-icon aria-hidden="true"><i-ep-Connection /></el-icon>
          <h3>还没有绑定父母</h3>
          <p>点击“绑定父母”输入父母注册时的手机号。如果父母已发来邀请，请在“收到的申请”中确认。</p>
        </div>
        <ul v-else class="member-list">
          <li v-for="elder in elders" :key="elder.id">
            <div class="member-detail">
              <strong>{{ elder.name || '家人' }}</strong>
              <a v-if="dialablePhone(elder.phone)" :href="'tel:' + dialablePhone(elder.phone)">
                <el-icon aria-hidden="true"><i-ep-Phone /></el-icon>
                {{ elder.phone }}
              </a>
            </div>
            <el-button
              type="danger"
              plain
              :disabled="busy"
              @click="changeRelationship('unbind', elder)"
            >
              解除绑定
            </el-button>
          </li>
        </ul>
        <p class="share-note">
          <el-icon aria-hidden="true"><i-ep-Lock /></el-icon>
          绑定后可以查看家人的健康记录、用药和求助信息。任一方解除绑定后，这些信息将停止共享。
        </p>
      </section>

      <section id="applications" tabindex="-1" class="family-panel">
        <header class="family-panel-heading">
          <h2>
            <el-icon aria-hidden="true"><i-ep-Connection /></el-icon>
            绑定申请
          </h2>
        </header>
        <el-skeleton v-if="requestsLoading" :rows="4" animated />
        <div v-else-if="requestsError" class="family-alert" role="alert">
          {{ requestsError }}
          <el-button :disabled="busy" @click="refresh">重试</el-button>
        </div>
        <template v-else>
          <div id="incoming" tabindex="-1" class="request-group">
            <h3>
              收到的申请
              <span>{{ incoming.length }}</span>
            </h3>
            <p v-if="!incoming.length">暂无需要你确认的申请。</p>
            <ul v-else class="pending-list">
              <li v-for="entry in incoming" :key="entry.id">
                <div class="member-detail">
                  <strong>{{ entry.elderName || '家人' }}</strong>
                  <span v-if="entry.elderPhoneMasked">{{ entry.elderPhoneMasked }}</span>
                  <time :datetime="entry.createTime">{{ formatDate(entry.createTime) }}</time>
                </div>
                <div class="request-actions">
                  <el-button
                    type="primary"
                    :disabled="busy"
                    @click="changeRelationship('accept', entry)"
                  >
                    接受
                  </el-button>
                  <el-button :disabled="busy" @click="changeRelationship('reject', entry)">
                    拒绝
                  </el-button>
                </div>
              </li>
            </ul>
          </div>
          <div id="outgoing" tabindex="-1" class="request-group">
            <h3>
              等待对方确认
              <span>{{ outgoing.length }}</span>
            </h3>
            <p v-if="!outgoing.length">暂无已发出的申请。</p>
            <p v-if="outgoing.length">
              请父母打开「我的」，在「待确认的邀请」中核对姓名后点「同意」。
            </p>
            <ul v-if="outgoing.length" class="outgoing-list">
              <li v-for="entry in outgoing" :key="entry.id">
                <div class="member-detail">
                  <strong>{{ entry.targetName || '家人' }}</strong>
                  <time :datetime="entry.createTime">{{ formatDate(entry.createTime) }}</time>
                </div>
                <el-button :disabled="busy" @click="changeRelationship('withdraw', entry)">
                  撤回申请
                </el-button>
              </li>
            </ul>
          </div>
        </template>
      </section>
    </div>
    <BindingDialog v-model="bindVisible" @sent="refresh" />
  </div>
</template>
<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { getPendingBindForFamily, handleBindRequest } from '@/api/family'
import BindingDialog from '@/components/family/BindingDialog.vue'
import { getOutgoingRequests, withdrawBindRequest, unbindMember } from '@/api/relationships'
import { useFamilyEvents } from '@/composables/useFamilyEvents'
import { useFamilyCare } from '@/composables/useFamilyCare'
import { useSectionFocus } from '@/composables/useSectionFocus'
import { confirmDialog, message } from '@/utils/feedback'
import { dialablePhone, formatDate } from '@/components/family/presentation'
import '@/components/family/family.css'

const userName = localStorage.getItem('userName') || '家人'
const session = localStorage.getItem('authToken')
const scope = new AbortController()
const current = () => !scope.signal.aborted && session === localStorage.getItem('authToken')
const options = { skipLoading: true, skipErrorMessage: true }
const { elders, loading, membersError, loadElders } = useFamilyCare({ withInsight: false })
const incoming = ref([])
const outgoing = ref([])
const requestsLoading = ref(true)
const requestsError = ref('')
const acting = ref(false)
const busy = computed(() => acting.value || loading.value || requestsLoading.value)
const bindVisible = ref(false)

let requestVersion = 0
async function loadRequests(silent = false) {
  const version = ++requestVersion
  if (!silent) requestsLoading.value = true
  requestsError.value = ''
  if (!silent) {
    incoming.value = []
    outgoing.value = []
  }
  try {
    const [received, sent] = await Promise.all([
      getPendingBindForFamily(options),
      getOutgoingRequests(options)
    ])
    if (!current() || version !== requestVersion) return
    if (!Array.isArray(received) || !Array.isArray(sent)) throw new Error('申请列表格式有误')
    incoming.value = received
    outgoing.value = sent
  } catch {
    if (current() && version === requestVersion) requestsError.value = '无法获取申请列表，请重试。'
  } finally {
    if (current() && version === requestVersion) requestsLoading.value = false
  }
}

function refresh() {
  return Promise.all([loadElders(), loadRequests()])
}
async function changeRelationship(action, entry) {
  if (busy.value || !current()) return
  const name = entry.name || entry.targetName || entry.elderName || '这位家人'
  const actions = {
    unbind: {
      title: '解除绑定',
      text: `确认解除与${name}的绑定吗？解除后将不能查看健康、留言和求助记录，重新绑定还需对方同意。`,
      submit: () => unbindMember(entry.id, options),
      success: '已解除绑定'
    },
    withdraw: {
      title: '撤回申请',
      text: `撤回向${name}发出的绑定申请吗？`,
      submit: () => withdrawBindRequest(entry.id, options),
      success: '已撤回申请'
    },
    accept: {
      title: '接受绑定',
      text: `请确认${name}是你的家人。绑定后可以访问对方的健康记录和家庭留言。`,
      submit: () => handleBindRequest(entry.id, { action }, options),
      success: '已建立家庭绑定'
    },
    reject: {
      title: '拒绝申请',
      text: `确定拒绝来自${name}的绑定申请吗？`,
      submit: () => handleBindRequest(entry.id, { action }, options),
      success: '已拒绝申请'
    }
  }
  const operation = actions[action]
  acting.value = true
  try {
    await confirmDialog(operation.text, operation.title, {
      signal: scope.signal,
      confirmButtonText: operation.title
    })
    if (!current()) return
    await operation.submit()
    if (!current()) return
    message.success(operation.success)
    await refresh()
  } catch (error) {
    if (error !== 'cancel' && current()) {
      message.error(error.message || '操作未完成，请重新查看申请状态。')
      await refresh()
    }
  } finally {
    acting.value = false
  }
}

useFamilyEvents(['sync', 'binding'], () => Promise.all([loadElders(true), loadRequests(true)]))
onMounted(refresh)
useSectionFocus(
  ['incoming', 'outgoing', 'family'],
  () => !requestsLoading.value && !loading.value,
  'applications'
)
onBeforeUnmount(() => scope.abort())
</script>
<style scoped>
.profile-header,
.identity,
.request-actions,
li,
.request-group h3,
.member-detail a {
  display: flex;
  align-items: center;
  gap: 12px;
}
.profile-header,
li {
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 14px;
}
.profile-header {
  padding-block: 4px;
}
.identity {
  min-width: 0;
}
.identity > span {
  display: grid;
  place-items: center;
  width: 60px;
  height: 60px;
  flex: none;
  border-radius: 50%;
  background: var(--ds-accent);
  color: white;
  font-size: 26px;
  font-weight: 700;
}
.identity p {
  margin: 0;
  color: var(--ds-muted);
}
.identity h1 {
  margin: 0;
  font-size: 28px;
  overflow-wrap: anywhere;
  line-height: 1.4;
  font-weight: 750;
}
.bind-button .el-icon {
  margin-right: 6px;
}
.profile-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.15fr) minmax(0, 1fr);
  gap: 24px;
  align-items: start;
}
ul {
  padding: 0;
  margin: 0;
  list-style: none;
}
li {
  padding: 16px 0;
  border-top: 1px solid var(--ds-line);
}
.member-detail {
  display: grid;
  gap: 2px;
  min-width: 0;
  overflow-wrap: anywhere;
}
.member-detail strong,
.request-group h3,
.empty-members h3 {
  font-size: 18px;
  font-weight: 700;
}
.member-detail a {
  gap: 6px;
  color: var(--ds-accent-hover);
  text-decoration: none;
  min-height: 44px;
}
.member-detail a:hover {
  text-decoration: underline;
}
.member-detail time,
.request-group p,
.empty-members p {
  color: var(--ds-muted);
}
.request-actions {
  gap: 8px;
  justify-content: flex-end;
}
.request-group h3 {
  margin: 0 0 10px;
}
.request-group h3 span {
  display: grid;
  place-items: center;
  min-width: 28px;
  height: 28px;
  color: var(--ds-accent-hover);
  background: #ecf5ee;
  border-radius: 50%;
  font-size: 15px;
}
.request-group + .request-group {
  margin-top: 24px;
  padding-top: 22px;
  border-top: 1px solid var(--ds-line);
}
.request-group p {
  margin: 0;
}
.empty-members {
  padding: 12px 0;
  text-align: center;
}
.empty-members h3 {
  margin: 12px 0 8px;
}
.empty-members p {
  margin: 0 auto;
  max-width: 390px;
  line-height: 1.75;
}
.empty-members .el-icon {
  color: var(--ds-accent);
  font-size: 36px;
}
.share-note {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  padding: 16px;
  margin: 18px 0 0;
  color: #375e4e;
  background: #edf6ef;
  line-height: 1.7;
  border-radius: 15px;
}
.share-note .el-icon {
  margin-top: 4px;
  font-size: 19px;
  flex: none;
}
.bind-tip {
  color: var(--ds-muted);
}
.bind-error {
  color: #973b25;
}
.member-detail + .el-button--danger {
  --el-button-text-color: #983e2a;
  --el-button-bg-color: #fff9f5;
  --el-button-border-color: #e6bdaf;
  --el-button-hover-bg-color: #983e2a;
  --el-button-hover-border-color: #983e2a;
}
@media (max-width: 520px) {
  .identity > span {
    width: 46px;
    height: 46px;
    font-size: 21px;
  }
  .identity h1 {
    font-size: 22px;
  }
  .profile-header {
    gap: 10px;
  }
}
@media (max-width: 860px) {
  .profile-grid {
    grid-template-columns: minmax(0, 1fr);
    gap: 16px;
  }
}
</style>
