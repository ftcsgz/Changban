<template>
  <section class="security-center">
    <header>
      <h1>账号安全</h1>
      <p>提前保存找回方式，忘记用户名或密码时即可自行找回。</p>
    </header>
    <div v-if="!settings" class="security-card">
      <p v-if="problem" class="auth-warning" role="alert">{{ problem }}</p>
      <button v-if="problem" class="site-button" type="button" @click="load">重新读取</button>
      <p v-else role="status">正在读取安全设置…</p>
    </div>
    <template v-else>
      <section class="security-card">
        <h2>备用恢复码</h2>
        <p v-if="settings.backupExpiresAt">
          已生成，可用至 {{ format(settings.backupExpiresAt) }}。
        </p>
        <p v-else>还没有可用的备用码。</p>
        <p>备用码有效期为 365 天，只能使用一次。即使没有邮箱，也能用它找回账号。</p>
        <div v-if="newCode" class="saved" role="status">
          <strong>请现在抄下或复制，离开后不再显示</strong>
          <code>{{ newCode }}</code>
          <p>请单独妥善保管，勿发送给他人或放在家庭留言中。</p>
          <div class="actions">
            <button
              v-if="canCopy"
              class="site-button site-button--light"
              type="button"
              @click="copyCode"
            >
              {{ copyLabel }}
            </button>
            <button class="site-button" type="button" @click="newCode = ''">已保存，隐藏</button>
          </div>
        </div>
        <form v-else-if="panel === 'backup'" class="auth-form" novalidate @submit.prevent="issue">
          <p v-if="settings.backupExpiresAt" class="auth-hint">
            确认生成后，旧备用码会立即失效。请保存新码。
          </p>
          <PasswordField
            v-model="password"
            label="当前密码"
            name="current-password"
            :error="passwordError"
            @edit="passwordError = ''"
          />
          <p v-if="problem" class="auth-warning" role="alert">{{ problem }}</p>
          <div class="actions">
            <button class="site-button" type="submit" :disabled="busy">确认生成</button>
            <button
              class="site-button site-button--light"
              type="button"
              :disabled="busy"
              @click="open('')"
            >
              取消
            </button>
          </div>
        </form>
        <button v-else class="site-button" type="button" :disabled="busy" @click="open('backup')">
          {{ settings.backupExpiresAt ? '重新生成备用码' : '生成备用码' }}
        </button>
      </section>
      <section class="security-card">
        <h2>找回邮箱</h2>
        <p v-if="settings.email" role="status">已验证 {{ settings.email }}</p>
        <p v-else>尚未验证邮箱。</p>
        <p v-if="!settings.mailAvailable">
          本站暂未启用邮件发送。{{
            settings.backupExpiresAt ? '找回账号时，请使用保存的备用码。' : '请先保存备用恢复码。'
          }}
        </p>
        <form v-else-if="panel === 'email'" class="auth-form" novalidate @submit.prevent="bind">
          <PasswordField
            v-model="password"
            label="当前密码"
            name="current-password"
            :error="passwordError"
            @edit="passwordError = ''"
          />
          <EmailVerify
            ref="verifier"
            v-model:email="email"
            v-model:code="code"
            mode="bind"
            :password="password"
          />
          <p v-if="problem" class="auth-warning" role="alert">{{ problem }}</p>
          <div class="actions">
            <button class="site-button" type="submit" :disabled="busy">确认验证</button>
            <button
              class="site-button site-button--light"
              type="button"
              :disabled="busy"
              @click="open('')"
            >
              取消
            </button>
          </div>
        </form>
        <button
          v-else
          class="site-button site-button--light"
          type="button"
          :disabled="busy"
          @click="open('email')"
        >
          {{ settings.email ? '更换邮箱' : '验证邮箱' }}
        </button>
      </section>
    </template>
  </section>
</template>
<script setup>
import { nextTick, onMounted, ref } from 'vue'
import PasswordField from '@/components/auth/PasswordField.vue'
import EmailVerify from '@/components/auth/EmailVerify.vue'
import { securitySettings, createBackup, bindEmail } from '@/api/recovery'
const settings = ref(null)
const panel = ref('')
const busy = ref(false)
const problem = ref('')
const password = ref('')
const passwordError = ref('')
const verifier = ref(null)
const code = ref('')
const email = ref('')
const newCode = ref('')
const copyLabel = ref('复制备用码')
const canCopy = !!navigator.clipboard?.writeText
const format = (value) => String(value).slice(0, 16).replace('T', ' ')
function open(target) {
  password.value = ''
  passwordError.value = ''
  code.value = ''
  email.value = ''
  problem.value = ''
  panel.value = target
  if (target) nextTick(() => document.getElementById('current-password')?.focus())
}
function valid(form) {
  problem.value = ''
  passwordError.value = password.value ? '' : '请输入当前密码。'
  const emailValid = panel.value !== 'email' || verifier.value?.validate()
  if (!passwordError.value && emailValid) return true
  nextTick(() => form.querySelector('[aria-invalid=true]')?.focus())
  return false
}
async function copyCode() {
  try {
    await navigator.clipboard.writeText(newCode.value)
    copyLabel.value = '已复制'
  } catch {
    copyLabel.value = '请长按选中复制'
  }
}
async function load() {
  problem.value = ''
  try {
    settings.value = await securitySettings()
  } catch (error) {
    problem.value = error.message
  }
}
async function issue(event) {
  if (busy.value || !valid(event.currentTarget)) return
  busy.value = true
  try {
    const issued = await createBackup(password.value)
    settings.value.backupExpiresAt = issued.expiresAt
    newCode.value = issued.code
    copyLabel.value = '复制备用码'
    open('')
  } catch (error) {
    problem.value = error.message
  } finally {
    busy.value = false
  }
}
async function bind(event) {
  if (busy.value || !valid(event.currentTarget)) return
  busy.value = true
  try {
    await bindEmail({ email: email.value, code: code.value, password: password.value })
    open('')
    settings.value = null
    await load()
  } catch (error) {
    problem.value = error.message
  } finally {
    busy.value = false
  }
}
onMounted(load)
</script>
<style scoped>
.security-center {
  --site-brand: var(--ds-accent);
  --site-brand-hover: var(--ds-accent-hover);
  --site-brand-soft: #eaf4ed;
  --site-text: var(--ds-text);
  --site-text-muted: var(--ds-muted);
  display: grid;
  gap: 22px;
  max-width: 760px;
  margin-inline: auto;
  line-height: 1.65;
  color: var(--ds-text);
}
h1 {
  font-size: clamp(27px, 4vw, 34px);
}
h2 {
  font-size: 23px;
}
p {
  color: var(--ds-muted);
  overflow-wrap: anywhere;
}
p.auth-warning {
  color: #9c3829;
}
.security-card,
.saved {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  justify-items: start;
  gap: 12px;
  min-width: 0;
  padding: clamp(16px, 4vw, 28px);
  border-radius: 20px;
  background: #fff;
  border: 1px solid var(--ds-line);
}
.saved {
  background: #f1fbf5;
  padding: 16px;
  max-width: 100%;
}
.saved code {
  overflow-wrap: anywhere;
  user-select: all;
  font-size: 20px;
  font-weight: 700;
  letter-spacing: 1px;
  max-width: 100%;
}
.actions {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
}
.auth-form {
  width: min(100%, 480px);
}
button:disabled {
  opacity: 0.65;
  cursor: wait;
}
</style>
