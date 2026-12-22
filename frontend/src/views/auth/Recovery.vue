<template>
  <AuthShell :title="accountOnly ? '找回用户名' : '重置密码'" :description="description">
    <div v-if="done" class="result" role="status">
      <strong>密码已重置</strong>
      <p>
        原来登录的设备已退出，旧备用码也已失效。请用新密码登录，再到“账号安全”生成新的备用恢复码。
      </p>
      <RouterLink class="site-button" to="/login">返回登录</RouterLink>
    </div>
    <form
      v-else-if="!verified"
      class="auth-form"
      novalidate
      :aria-busy="busy"
      @submit.prevent="identify"
    >
      <fieldset v-if="mailState === 'enabled'" class="auth-roles">
        <legend>选择验证方式</legend>
        <div>
          <label :class="{ 'is-active': !offline }">
            <input v-model="offline" type="radio" :value="false" @change="clear" />
            已验证邮箱
          </label>
          <label :class="{ 'is-active': offline }">
            <input v-model="offline" type="radio" :value="true" @change="clear" />
            备用恢复码
          </label>
        </div>
      </fieldset>
      <p v-else class="auth-fineprint" role="status">{{ mailNote }}</p>
      <div v-if="usingBackup" class="auth-field">
        <label for="backup">一次性备用恢复码</label>
        <input
          id="backup"
          v-model.trim="backup"
          type="text"
          required
          autocomplete="off"
          maxlength="64"
          spellcheck="false"
          placeholder="请填写或粘贴保存的恢复码"
          :aria-invalid="!!backupError"
          :aria-describedby="backupError ? 'backup-error backup-hint' : 'backup-hint'"
          @input="editBackup"
        />
        <p v-if="backupError" id="backup-error" class="auth-field-error">{{ backupError }}</p>
        <p id="backup-hint" class="auth-hint">验证成功后，这个备用码就会失效。登录后请生成新码。</p>
      </div>
      <EmailVerify v-else ref="verifier" v-model:email="email" v-model:code="code" mode="recover" />
      <p v-if="problem" class="auth-warning" role="alert">{{ problem }}</p>
      <button type="submit" class="site-button auth-submit" :disabled="busy">
        {{ busy ? '正在验证…' : '验证身份' }}
      </button>
      <p class="auth-fineprint">
        若仍能登录，点右上角头像，进入“账号安全”设置找回方式。未提前设置时，无法自助找回。
      </p>
      <RouterLink class="site-link" to="/login">返回登录</RouterLink>
    </form>
    <div v-else class="result">
      <p ref="result" tabindex="-1" role="status">
        你的用户名是
        <strong>{{ verified.username }}</strong>
      </p>
      <p v-if="verified.usedBackup" class="auth-hint" role="status">
        备用码已使用。若也忘了密码，请留在本页重置，离开后不能再用这个码。
      </p>
      <template v-if="accountOnly">
        <button type="button" class="site-button" @click="startReset">忘了密码，现在重置</button>
        <RouterLink class="site-button site-button--light" to="/login">记得密码，去登录</RouterLink>
      </template>
      <form v-else class="auth-form" novalidate :aria-busy="busy" @submit.prevent="reset">
        <PasswordField
          v-model="nextPassword"
          is-new
          label="新密码"
          placeholder="设置 6 至 20 个字符"
          :error="passwordError"
          @edit="clearPasswordErrors"
        />
        <PasswordField
          v-model="confirmation"
          is-new
          name="confirmation"
          label="确认新密码"
          placeholder="再次输入新密码"
          :error="confirmationError"
          @edit="confirmationError = ''"
        />
        <p v-if="problem" class="auth-warning" role="alert">{{ problem }}</p>
        <button class="site-button auth-submit" type="submit" :disabled="busy">
          {{ busy ? '正在保存…' : '确认重置' }}
        </button>
        <RouterLink class="site-link" to="/login">记得密码，返回登录</RouterLink>
      </form>
      <button type="button" class="site-link continue" :disabled="busy" @click="restart">
        重新验证身份
      </button>
    </div>
  </AuthShell>
</template>
<script setup>
import { computed, nextTick, ref, watch } from 'vue'
import { onBeforeRouteLeave, useRoute } from 'vue-router'
import { confirmDialog } from '@/utils/feedback'
import AuthShell from '@/components/auth/AuthShell.vue'
import PasswordField from '@/components/auth/PasswordField.vue'
import EmailVerify from '@/components/auth/EmailVerify.vue'
import { verify, resetPassword } from '@/api/recovery'
import { useRecoveryOptions } from '@/composables/useRecoveryOptions'
const { mailState, mailNote } = useRecoveryOptions()
const accountOnly = ref(useRoute().query.account === '1')
const offline = ref(false)
const usingBackup = computed(() => offline.value || mailState.value !== 'enabled')
const verifier = ref(null)
const result = ref(null)
const verified = ref(null)
const done = ref(false)
const busy = ref(false)
const email = ref('')
const code = ref('')
const backup = ref('')
const nextPassword = ref('')
const confirmation = ref('')
const problem = ref('')
const backupError = ref('')
const passwordError = ref('')
const confirmationError = ref('')
const description = computed(() =>
  done.value
    ? '请重新登录常伴。'
    : verified.value
      ? '验证已通过。需要改密码时，请在 5 分钟内完成。'
      : '验证身份后即可查看用户名或设置新密码。'
)

// A backup code is consumed at verification, even if the user only asked for the username.
function warnBeforeUnload(event) {
  event.preventDefault()
  event.returnValue = true
}
watch(
  () => verified.value?.usedBackup,
  (used, _, onCleanup) => {
    if (!used) return
    window.addEventListener('beforeunload', warnBeforeUnload)
    onCleanup(() => window.removeEventListener('beforeunload', warnBeforeUnload))
  }
)
async function canDiscardVerification() {
  if (!verified.value?.usedBackup) return true
  try {
    await confirmDialog(
      '备用码已使用。若忘了密码，请先留在本页设置新密码。离开后需要其他找回方式才能重置。',
      '确定结束这次验证吗？',
      { confirmButtonText: '结束验证', cancelButtonText: '留在本页' }
    )
    return true
  } catch {
    return false
  }
}
onBeforeRouteLeave(() => canDiscardVerification())
async function restart() {
  if (await canDiscardVerification()) clear()
}
async function startReset() {
  accountOnly.value = false
  await nextTick()
  document.getElementById('password')?.focus()
}
function editBackup() {
  offline.value = true
  backupError.value = ''
  problem.value = ''
}
function clearPasswordErrors() {
  passwordError.value = ''
  confirmationError.value = ''
}
function clear() {
  problem.value = ''
  backupError.value = ''
  clearPasswordErrors()
  code.value = ''
  backup.value = ''
  verified.value = null
  nextPassword.value = ''
  confirmation.value = ''
}
async function identify(event) {
  if (busy.value) return
  problem.value = ''
  const usedBackup = usingBackup.value
  if (usedBackup && !backup.value) backupError.value = '请输入您保存的备用恢复码。'
  if (backupError.value || (!usedBackup && !verifier.value?.validate())) {
    const form = event.currentTarget
    await nextTick()
    form.querySelector('[aria-invalid=true]')?.focus()
    return
  }
  busy.value = true
  try {
    const response = await verify(
      usedBackup ? { backup: backup.value } : { email: email.value, code: code.value }
    )
    verified.value = { ...response, usedBackup }
    backup.value = ''
    code.value = ''
    await nextTick()
    result.value?.focus()
  } catch (error) {
    problem.value = error.message
  } finally {
    busy.value = false
  }
}
async function reset(event) {
  if (busy.value) return
  problem.value = ''
  clearPasswordErrors()
  if (!nextPassword.value.trim() || nextPassword.value.length < 6) {
    passwordError.value = '密码需为 6 至 20 个字符，不能全是空格。'
  } else if (nextPassword.value !== confirmation.value) {
    confirmationError.value = '两次密码不同，请重新输入。'
  }
  if (passwordError.value || confirmationError.value) {
    const form = event.currentTarget
    await nextTick()
    form.querySelector('[aria-invalid=true]')?.focus()
    return
  }
  busy.value = true
  try {
    await resetPassword(verified.value.ticket, nextPassword.value)
    done.value = true
    clear()
  } catch (error) {
    problem.value = error.message
  } finally {
    busy.value = false
  }
}
</script>
<style scoped>
.result {
  display: grid;
  gap: 14px;
  overflow-wrap: anywhere;
}
.result strong {
  font-size: 22px;
  color: var(--site-brand);
}
.continue {
  background: none;
  border: none;
  font-size: 16px;
}
</style>
