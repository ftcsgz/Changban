<template>
  <section id="family" class="people" tabindex="-1">
    <header>
      <h2>家庭成员</h2>
      <div class="actions">
        <el-button text type="primary" :loading="loading" :disabled="busy" @click="load">
          刷新
        </el-button>
        <el-button type="primary" :disabled="busy" @click="bindVisible = true">
          <el-icon aria-hidden="true"><i-ep-Plus /></el-icon>
          绑定家人
        </el-button>
      </div>
    </header>
    <p v-if="error" role="alert">无法读取家庭信息，请点击刷新重试。</p>
    <template v-else-if="!loading">
      <article v-if="requests.length" id="incoming" tabindex="-1" class="requests">
        <h3>待确认的邀请</h3>
        <p>确认是自己的家人后再同意。绑定后，对方可查看健康记录、留言和求助，也能管理用药提醒。</p>
        <div v-for="r in requests" :key="r.id" class="member">
          <strong>{{ r.familyName || '家人' }} {{ r.familyPhoneMasked || '' }}</strong>
          <div>
            <el-button :disabled="busy" type="primary" @click="act(r, 'accept')">同意</el-button>
            <el-button :disabled="busy" @click="act(r, 'reject')">拒绝</el-button>
          </div>
        </div>
      </article>
      <p v-else-if="$route.hash === '#incoming'" id="incoming" tabindex="-1" role="status">
        目前没有待确认的邀请。
      </p>
      <article v-if="outgoing.length" id="outgoing" tabindex="-1" class="requests">
        <h3>我发出的申请</h3>
        <p>请子女打开「我的」，在「收到的申请」中核对姓名后点「接受」。</p>
        <div v-for="entry in outgoing" :key="entry.id" class="member">
          <div>
            <strong>{{ entry.targetName || '家人' }}</strong>
            <p>等待对方确认</p>
          </div>
          <el-button :disabled="busy" @click="act(entry, 'withdraw')">撤回</el-button>
        </div>
      </article>
      <div v-for="member in people" :key="member.id" class="member">
        <div class="identity">
          <el-avatar :size="46">{{ member.name?.[0] || '家' }}</el-avatar>
          <div>
            <strong>{{ member.name }}</strong>
            <a v-if="member.phone" :href="'tel:' + member.phone">{{ member.phone }}</a>
          </div>
        </div>
        <el-button text type="danger" :disabled="busy" @click="act(member, 'unbind')">
          解除绑定
        </el-button>
      </div>
      <p v-if="!people.length && !requests.length && !outgoing.length">
        您还没有绑定家人。点「绑定家人」，输入子女注册时的手机号。子女发来的申请也会显示在这里。
      </p>
    </template>
    <BindingDialog v-model="bindVisible" as-elder @sent="load" />
  </section>
</template>
<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'
import BindingDialog from '@/components/family/BindingDialog.vue'
import { useFamilyEvents } from '@/composables/useFamilyEvents'
import { useSectionFocus } from '@/composables/useSectionFocus'
import { getMyFamily, getPendingBindForElder, handleBindRequest } from '@/api/family'
import { getOutgoingRequests, unbindMember, withdrawBindRequest } from '@/api/relationships'
import { confirmDialog, message } from '@/utils/feedback'
const people = ref([]),
  requests = ref([]),
  outgoing = ref([]),
  bindVisible = ref(false),
  loading = ref(false),
  error = ref(false),
  busy = ref(false)
const scope = new AbortController()
const session = localStorage.getItem('authToken')
const currentSession = () => !scope.signal.aborted && session === localStorage.getItem('authToken')
const options = { signal: scope.signal, skipLoading: true, skipErrorMessage: true }
let version = 0
async function load(silent = false) {
  const current = ++version
  if (silent !== true) loading.value = true
  error.value = false
  try {
    const data = await Promise.all([
      getMyFamily(options),
      getPendingBindForElder(options),
      getOutgoingRequests(options)
    ])
    if (current === version && currentSession())
      [people.value, requests.value, outgoing.value] = data
  } catch {
    if (current === version) error.value = true
  } finally {
    if (current === version) loading.value = false
  }
}
async function act(person, action) {
  if (busy.value || !currentSession()) return
  busy.value = true
  const name = person.familyName || person.targetName || person.name || '这位家人'
  const [title, text, success] = {
    unbind: ['解除绑定', '解除后，' + name + ' 将无法再查看您的记录。', '已解除绑定'],
    withdraw: ['撤回申请', '确定撤回发给 ' + name + ' 的绑定申请吗？', '已撤回申请'],
    accept: ['同意绑定', '确定同意 ' + name + ' 的绑定申请并共享您的记录吗？', '已绑定家人'],
    reject: ['拒绝邀请', '确定拒绝 ' + name + ' 的绑定申请吗？', '已拒绝邀请']
  }[action]
  try {
    await confirmDialog(text, title, { signal: scope.signal, confirmButtonText: title })
    if (!currentSession()) return
    if (action === 'unbind') await unbindMember(person.id, options)
    else if (action === 'withdraw') await withdrawBindRequest(person.id, options)
    else await handleBindRequest(person.id, { action }, options)
    if (!currentSession()) return
    message.success(success)
    await load()
  } catch (err) {
    if (err !== 'cancel' && currentSession()) {
      message.error(err.message || '操作未完成，请重新查看申请状态。')
      await load()
    }
  } finally {
    busy.value = false
  }
}
useFamilyEvents(['binding', 'sync'], () => load(true))
useSectionFocus(['incoming', 'outgoing', 'family'], () => !loading.value, 'family')
onMounted(load)
onBeforeUnmount(() => scope.abort())
</script>
<style scoped>
.people {
  display: grid;
  min-width: 0;
  gap: 16px;
}
header,
.member,
.identity {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 10px;
  flex-wrap: wrap;
}
.identity {
  justify-content: flex-start;
}
.actions {
  display: flex;
  align-items: center;
  margin-left: auto;
}
.actions .el-icon {
  margin-right: 6px;
}
p {
  color: var(--ds-muted);
  font-size: 17px;
  line-height: 1.75;
}
a {
  display: block;
  color: var(--ds-accent);
  text-decoration: underline;
}
.member {
  border-top: 1px solid var(--ds-line);
  padding: 16px 0 4px;
  overflow-wrap: anywhere;
}
.requests {
  background: #edf6ed;
  border-radius: 14px;
  padding: 18px;
}
.requests > p {
  margin: 6px 0 16px;
}
.el-avatar {
  background: var(--ds-accent);
}
</style>
