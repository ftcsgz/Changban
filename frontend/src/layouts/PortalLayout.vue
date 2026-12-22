<template>
  <div class="portal" :class="elder ? 'elder-portal' : 'family-portal'">
    <a href="#workspace" class="portal-skip">跳到主要内容</a>
    <header class="portal-head">
      <div class="portal-bar">
        <router-link :to="root + '/home'" class="portal-brand">
          <img src="/favicon.svg" width="42" height="42" alt="" />
          <b>常伴</b>
          <span>{{ elder ? '父母端' : '子女端' }}</span>
        </router-link>
        <nav aria-label="主导航">
          <router-link v-for="item in nav" :key="item.path" :to="root + '/' + item.path">
            <el-icon aria-hidden="true"><component :is="item.icon" /></el-icon>
            {{ item.label }}
          </router-link>
        </nav>
        <div class="tools">
          <span
            class="live-state"
            :data-state="state"
            role="status"
            :aria-label="stateLabel"
            :title="stateLabel"
          >
            <span>{{ stateLabel }}</span>
          </span>
          <button
            v-if="elder && speech"
            class="read"
            type="button"
            aria-label="朗读本页操作指引"
            @click="readGuide"
          >
            <el-icon><Headset /></el-icon>
            听指引
          </button>
          <InboxLink v-if="started" :elder="elder" />
          <el-dropdown trigger="click" @command="account">
            <button class="account" type="button" aria-label="打开账户菜单">
              <b>{{ name.slice(0, 1) }}</b>
              <span>{{ name }}</span>
              <el-icon><ArrowDown /></el-icon>
            </button>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="profile">个人中心</el-dropdown-item>
                <el-dropdown-item command="security">账号安全</el-dropdown-item>
                <el-dropdown-item command="help">使用帮助</el-dropdown-item>
                <el-dropdown-item command="logout" divided>退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </div>
    </header>
    <FamilyUpdates v-if="started" :elder="elder" :offline="state === 'retrying'" />
    <main id="workspace" tabindex="-1" class="portal-main">
      <RecoveryNudge v-if="started" />
      <router-view v-if="started" />
      <p v-else class="connecting" role="status">正在连接常伴…</p>
    </main>
  </div>
</template>
<script setup>
import { computed, onBeforeUnmount, watch } from 'vue'
import { provideFamilyEvents } from '@/composables/useFamilyEvents'
import InboxLink from '@/components/family/InboxLink.vue'
import RecoveryNudge from '@/components/auth/RecoveryNudge.vue'
import FamilyUpdates from '@/components/family/FamilyUpdates.vue'
import { useRouter, useRoute } from 'vue-router'
import {
  House,
  Notebook,
  FirstAidKit,
  User,
  Headset,
  ArrowDown,
  Calendar,
  ChatDotRound
} from '@element-plus/icons-vue'
import { clearSession } from '@/utils/storagePrefs'
import { uiMode, voiceHelper } from '@/utils/uiTools'
const { elder } = defineProps({ elder: Boolean })
const route = useRoute(),
  router = useRouter()
const name = localStorage.getItem('userName') || (elder ? '长辈' : '家人')
const root = elder ? '/elder' : '/family'
const speech = voiceHelper.isSupported()
const { state, started } = provideFamilyEvents()
const stateLabel = computed(
  () => ({ connecting: '连接中', live: '实时同步', retrying: '重新连接中' })[state.value]
)
// A second tab can log out or switch users while this tab has a form open.
const session = localStorage.getItem('authToken')
function checkSession() {
  if (session !== localStorage.getItem('authToken')) window.location.replace('/login')
}
window.addEventListener('storage', checkSession)
window.addEventListener('pageshow', checkSession)
onBeforeUnmount(() => {
  window.removeEventListener('storage', checkSession)
  window.removeEventListener('pageshow', checkSession)
})
const nav = [
  {
    label: '首页',
    path: 'home',
    icon: House,
    guide:
      '还没绑定时，点绑定家人，输入子女注册时的手机号。点报平安留下今日记录。绑定后点站内求助，请家人联系您。求助后点查看求助进度，有新需要再点再次求助。紧急时请点紧急联络，直接打电话。'
  },
  {
    label: elder ? '健康记录' : '父母健康',
    path: 'health',
    icon: elder ? Notebook : FirstAidKit,
    guide:
      '点添加健康记录，记录血压、血糖或心率。往下找到今日生活记录，点运动记录步数，也能选择睡眠、体重或血氧。'
  },
  {
    label: elder ? '日常安排' : '家庭关怀',
    path: elder ? 'service' : 'care',
    icon: elder ? Calendar : ChatDotRound,
    guide:
      '点新增提醒设置用药时间。服药后点确认已服。关闭网页后，手机不会弹出提醒。也可以切换到日程与纪念日或安全联络。'
  },
  {
    label: '我的',
    path: 'profile',
    icon: User,
    guide: '点绑定家人可以邀请子女。您也能在这里确认或撤回绑定申请，或打开简化首页。'
  }
]
function readGuide() {
  const pages = {
    '/elder/security':
      '在账号安全中生成备用恢复码，妥善保存。忘记用户名或密码时，您可以用它找回账号。',
    '/elder/inbox':
      '点未读查看还没看过的消息。收到求助消息时点查看进度。收到绑定邀请时点查看申请，核对姓名后再同意。'
  }
  const sections = {
    '#contacts': '在紧急联系人里点电话号码就能拨号。点新增联系人可以添加家人的号码。',
    '#progress': '在求助进度里查看谁已接手和联系您。紧急时请直接打电话。',
    '#safety': '点立即报平安记录今天的平安。点发起求助请已绑定的家人联系您。紧急时请直接打电话。',
    '#schedule': '在日程与纪念日里管理今天的日程。重要日子旁边的添加按钮可以记录生日和纪念日。'
  }
  const help = route.path === '/elder/service' ? sections[route.hash] : pages[route.path]
  voiceHelper.speak(
    help ||
      nav.find((item) => route.path === root + '/' + item.path)?.guide ||
      '请从导航栏选择功能。'
  )
}
function account(command) {
  if (command === 'help') return router.push('/help')
  if (command === 'security') return router.push(root + '/security')
  if (command === 'profile') return router.push(root + '/profile')
  clearSession()
  uiMode.setStandardMode()
  router.replace('/login')
}
function stop() {
  if (speech && elder) window.speechSynthesis.cancel()
}
watch(() => route.fullPath, stop)
onBeforeUnmount(stop)
</script>
<style scoped>
.portal {
  min-height: 100dvh;
  background: var(--ds-page-bg);
  color: var(--ds-ink);
  font-size: 16px;
}
.elder-portal {
  font-size: 18px;
}
.portal-skip {
  position: fixed;
  left: -9999px;
  top: 8px;
  z-index: 70;
}
.portal-skip:focus {
  left: 12px;
  padding: 12px;
  background: white;
}
.portal-head {
  position: sticky;
  top: 0;
  background: rgba(255, 255, 255, 0.975);
  border-bottom: 1px solid var(--ds-line);
  z-index: 45;
}
.portal-bar,
.portal-main {
  width: min(var(--ds-page-max), calc(100% - 72px));
  margin: auto;
}
.portal-bar,
.portal-brand,
nav,
nav a,
.tools,
.account,
.read {
  display: flex;
  align-items: center;
}
.portal-bar {
  height: 80px;
  justify-content: space-between;
  gap: 24px;
}
.portal-brand {
  gap: 10px;
  color: #173d30;
  text-decoration: none;
  white-space: nowrap;
}
.portal-brand b {
  font-size: 24px;
  letter-spacing: 0.04em;
}
.portal-brand span {
  font-size: 14px;
  color: #4c655a;
  border-left: 1px solid var(--ds-line);
  padding-left: 12px;
}
nav {
  gap: clamp(8px, 2vw, 32px);
  height: 100%;
}
nav a {
  position: relative;
  height: 100%;
  gap: 8px;
  color: #54675e;
  font-weight: 600;
  white-space: nowrap;
  text-decoration: none;
}
nav a.router-link-active,
nav a:hover {
  color: var(--ds-accent);
}
nav a.router-link-active:after {
  content: '';
  position: absolute;
  bottom: 0;
  left: 10%;
  right: 10%;
  height: 4px;
  border-radius: 5px 5px 0 0;
  background: var(--ds-accent);
}
.connecting {
  color: var(--ds-muted);
  text-align: center;
  padding: 3rem 0;
}
.live-state {
  color: #416454;
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-size: 14px;
  white-space: nowrap;
}
.live-state::before {
  content: '';
  width: 8px;
  height: 8px;
  flex: none;
  border-radius: 50%;
  background: #81988a;
  box-shadow: 0 0 0 4px #eef2ed;
}
.live-state[data-state='live']::before {
  background: #23825e;
  box-shadow: 0 0 0 4px #e2f4e9;
}
.live-state[data-state='retrying']::before {
  background: #b45620;
  box-shadow: 0 0 0 4px #fff1e4;
}
@media (min-width: 821px) and (max-width: 1120px) {
  .live-state span {
    display: none;
  }
  .live-state {
    padding: 0 5px;
  }
}
@media (max-width: 820px) {
  .live-state {
    font-size: 13px;
    gap: 6px;
    padding: 0 3px;
  }
}
@media (max-width: 490px) {
  .live-state span {
    display: none;
  }
}
@media (max-width: 360px) {
  .tools {
    gap: 5px !important;
  }
}
.tools {
  gap: 16px;
}
button {
  cursor: pointer;
  font: inherit;
  min-height: 44px;
  border: 0;
}
.read {
  gap: 6px;
  padding: 0 14px;
  border-radius: 24px;
  color: var(--ds-accent);
  background: #edf6ef;
  font-size: 16px;
  font-weight: 600;
}
.account {
  gap: 8px;
  font-size: 16px;
  background: transparent;
  color: var(--ds-ink);
}
.account b {
  display: grid;
  place-items: center;
  width: 38px;
  height: 38px;
  border-radius: 50%;
  background: #d8eddf;
  color: #14563f;
}
.account span {
  max-width: 6em;
  overflow: hidden;
  white-space: nowrap;
  text-overflow: ellipsis;
}
.el-icon {
  font-size: 1.2em;
}
.portal-main {
  padding: 32px 0 64px;
  outline: none;
}
@media (max-width: 1050px) {
  .portal-brand span,
  .account span {
    display: none;
  }
  .tools {
    gap: 10px;
  }
  .portal-bar,
  .portal-main {
    width: calc(100% - 44px);
  }
  nav {
    gap: 16px;
  }
}
@media (max-width: 820px) {
  .portal-bar,
  .portal-main {
    width: calc(100% - 32px);
  }
  .portal-bar {
    height: 64px;
    gap: 6px;
  }
  .portal-brand img {
    width: 36px;
  }
  .portal-brand b {
    font-size: 22px;
  }
  .portal-main {
    padding: 20px 0 calc(102px + env(safe-area-inset-bottom));
  }
  nav {
    position: fixed;
    inset: auto 0 0;
    display: grid;
    grid-template-columns: repeat(4, 1fr);
    gap: 0;
    padding-bottom: env(safe-area-inset-bottom);
    background: white;
    height: auto;
    box-shadow: 0 -3px 18px #173c2d0b;
    border-top: 1px solid var(--ds-line);
  }
  nav a {
    flex-direction: column;
    justify-content: center;
    height: 72px;
    font-size: 15px;
    gap: 3px;
  }
  nav a .el-icon {
    font-size: 23px;
  }
  nav a.router-link-active {
    background: linear-gradient(#ebf7f0, white);
  }
  nav a.router-link-active:after {
    top: 0;
    bottom: auto;
    left: 33%;
    right: 33%;
    border-radius: 0 0 5px 5px;
  }
  .read {
    padding: 0 10px;
    font-size: 15px;
  }
  .account {
    gap: 3px;
  }
}
@media (min-width: 821px) and (max-width: 1180px) {
  .account span,
  .portal-brand span,
  .live-state span {
    display: none;
  }
  .portal-bar,
  nav {
    gap: 10px;
  }
  .tools {
    gap: 6px;
  }
}
@media (max-width: 400px) {
  .tools,
  .portal-brand {
    gap: 5px;
  }
  .read {
    padding: 0 6px;
    gap: 3px;
  }
  .account {
    padding: 0;
  }
  .account > .el-icon {
    display: none;
  }
}
@media (max-width: 350px) {
  .read {
    font-size: 0;
    width: 40px;
    justify-content: center;
    padding: 0;
  }
  .read .el-icon {
    font-size: 21px;
  }
}
</style>
