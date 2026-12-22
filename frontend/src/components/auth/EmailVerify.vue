<template>
  <div class="auth-field">
    <label for="email">{{ mode === 'bind' ? '新邮箱' : '找回邮箱' }}</label>
    <input
      id="email"
      ref="emailField"
      v-model.trim="email"
      autocomplete="email"
      type="email"
      placeholder="请输入邮箱地址"
      maxlength="254"
      required
      :disabled="sending"
      :aria-invalid="!!addressError"
      :aria-describedby="addressError ? 'email-error' : undefined"
      @input="changed"
    />
    <p v-if="addressError" id="email-error" class="auth-field-error" role="alert">
      {{ addressError }}
    </p>
  </div>
  <div class="auth-field">
    <label for="email-code">邮箱验证码</label>
    <div class="mail-row">
      <input
        id="email-code"
        v-model.trim="code"
        autocomplete="one-time-code"
        type="text"
        inputmode="numeric"
        placeholder="8 位数字"
        maxlength="8"
        pattern="[0-9]{8}"
        required
        :aria-invalid="!!codeError"
        :aria-describedby="codeError ? 'email-code-error' : undefined"
        @input="codeError = ''"
      />
      <button
        class="site-button site-button--light"
        type="button"
        :disabled="sending || cooldown > 0"
        @click="send"
      >
        {{ sending ? '发送中…' : cooldown ? cooldown + ' 秒后重发' : '发送验证码' }}
      </button>
    </div>
    <p v-if="codeError" id="email-code-error" class="auth-field-error" role="alert">
      {{ codeError }}
    </p>
    <p v-if="error" class="auth-warning" role="alert">{{ error }}</p>
    <p v-if="notice" class="auth-fineprint" role="status">{{ notice }}</p>
  </div>
</template>
<script setup>
import { onScopeDispose, ref } from 'vue'
import { requestCode } from '@/api/recovery'
const props = defineProps({
  mode: { type: String, required: true },
  password: { type: String, default: '' }
})
const email = defineModel('email', { type: String, required: true })
const code = defineModel('code', { type: String, required: true })
const emailField = ref(null)
const addressError = ref('')
const codeError = ref('')
const sending = ref(false)
const notice = ref('')
const error = ref('')
const cooldown = ref(0)
let timer
let active = true
function validateAddress() {
  addressError.value =
    emailField.value?.validity.valid && /@.+\..+/.test(email.value)
      ? ''
      : '请输入完整的邮箱地址，例如 name@example.com。'
  return !addressError.value
}
function validate() {
  const valid = validateAddress()
  codeError.value = valid && !/^\d{8}$/.test(code.value) ? '请输入邮件中的 8 位数字验证码。' : ''
  return valid && !codeError.value
}
defineExpose({ validate })
function changed() {
  clearInterval(timer)
  addressError.value = ''
  codeError.value = ''
  notice.value = ''
  error.value = ''
  code.value = ''
  cooldown.value = 0
}
async function send() {
  if (sending.value || cooldown.value) return
  notice.value = ''
  error.value = ''
  if (props.mode === 'bind' && !props.password) {
    error.value = '请先填写当前密码。'
    return
  }
  if (!validateAddress()) {
    emailField.value?.focus()
    return
  }
  codeError.value = ''
  sending.value = true
  try {
    const result = await requestCode(props.mode, email.value, props.password)
    if (!active) return
    notice.value = result.message
    cooldown.value = 60
    timer = setInterval(() => {
      if (--cooldown.value === 0) clearInterval(timer)
    }, 1000)
  } catch (e) {
    error.value = e.message
  } finally {
    sending.value = false
  }
}
onScopeDispose(() => {
  active = false
  clearInterval(timer)
})
</script>
<style scoped>
.mail-row {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  gap: 8px;
}
.mail-row .site-button {
  font-size: 16px;
  padding: 8px 12px;
}
.mail-row button:disabled {
  opacity: 0.7;
  cursor: default;
}
</style>
