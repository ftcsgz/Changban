<template>
  <AuthShell register>
    <form
      class="auth-form auth-register"
      novalidate
      :aria-busy="loading"
      @submit.prevent="handleRegister"
    >
      <fieldset class="auth-roles">
        <legend>选择身份</legend>
        <div>
          <label
            v-for="option in roles"
            :key="option.value"
            :class="{ 'is-active': form.role === option.value }"
          >
            <input v-model="form.role" name="role" type="radio" :value="option.value" required />
            {{ option.label }}
          </label>
        </div>
      </fieldset>
      <div class="auth-field">
        <label for="username">用户名</label>
        <input
          id="username"
          v-model="form.username"
          name="username"
          autocomplete="username"
          autocapitalize="none"
          spellcheck="false"
          placeholder="登录时使用，3 至 20 个字符"
          maxlength="20"
          required
          :aria-invalid="!!errors.username"
          :aria-describedby="errors.username ? 'username-error' : undefined"
          @input="errors.username = ''"
        />
        <p v-if="errors.username" id="username-error" class="auth-field-error">
          {{ errors.username }}
        </p>
      </div>
      <div class="auth-pair">
        <div class="auth-field">
          <label for="name">姓名</label>
          <input
            id="name"
            v-model="form.name"
            name="name"
            autocomplete="name"
            placeholder="家人看到的称呼"
            maxlength="20"
            required
            :aria-invalid="!!errors.name"
            :aria-describedby="errors.name ? 'name-error' : undefined"
            @input="errors.name = ''"
          />
          <p v-if="errors.name" id="name-error" class="auth-field-error">{{ errors.name }}</p>
        </div>
        <div class="auth-field">
          <label for="phone">手机号</label>
          <input
            id="phone"
            v-model="form.phone"
            name="phone"
            type="tel"
            inputmode="numeric"
            autocomplete="tel-national"
            placeholder="11 位，用于绑定"
            maxlength="11"
            required
            :aria-invalid="!!errors.phone"
            :aria-describedby="errors.phone ? 'phone-error' : undefined"
            @input="errors.phone = ''"
          />
          <p v-if="errors.phone" id="phone-error" class="auth-field-error">{{ errors.phone }}</p>
        </div>
      </div>
      <PasswordField
        v-model="form.password"
        is-new
        placeholder="设置 6 至 20 个字符"
        :error="errors.password"
        @edit="clearPasswordErrors"
      />
      <PasswordField
        v-model="confirmPassword"
        is-new
        name="confirmPassword"
        label="确认密码"
        placeholder="再次输入密码"
        :error="errors.confirmPassword"
        @edit="errors.confirmPassword = ''"
      />
      <label v-if="mailState === 'enabled'" class="mail-choice">
        <input v-model="withEmail" type="checkbox" />
        验证找回邮箱（可选）
      </label>
      <EmailVerify
        v-if="withEmail"
        ref="verifier"
        v-model:email="email"
        v-model:code="emailCode"
        mode="register"
      />
      <p v-else class="auth-hint" role="status">
        {{
          mailNote || '没有邮箱也可注册。'
        }}登录后，点右上角头像，进入“账号安全”生成并保存备用恢复码。忘记密码时会用到它。
      </p>
      <p class="auth-fineprint">
        注册前请阅读
        <RouterLink class="site-link" to="/privacy" target="_blank" rel="noopener">
          《隐私说明》
        </RouterLink>
        和
        <RouterLink class="site-link" to="/terms" target="_blank" rel="noopener">
          《服务条款》
        </RouterLink>
      </p>
      <p v-if="problem" role="alert" class="auth-warning">{{ problem }}</p>
      <button type="submit" class="site-button auth-submit" :disabled="loading">
        {{ loading ? '正在注册…' : '注册' }}
      </button>
    </form>
    <p class="auth-switch">
      已有账号？
      <RouterLink class="site-link" to="/login">直接登录</RouterLink>
    </p>
  </AuthShell>
</template>
<script setup>
import { nextTick, reactive, ref, watch } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { register } from '@/api/auth'
import { prepareLogin } from '@/components/auth/loginFlow'
import PasswordField from '@/components/auth/PasswordField.vue'
import AuthShell from '@/components/auth/AuthShell.vue'
import EmailVerify from '@/components/auth/EmailVerify.vue'
import { useRecoveryOptions } from '@/composables/useRecoveryOptions'

const { mailState, mailNote } = useRecoveryOptions()
const withEmail = ref(false)
const email = ref('')
const emailCode = ref('')
const verifier = ref(null)

const roles = [
  { value: 'ROLE_ELDER', label: '我是父母' },
  { value: 'ROLE_FAMILY', label: '我是子女' }
]
const router = useRouter()
const route = useRoute()
const form = reactive({ role: 'ROLE_ELDER', username: '', name: '', phone: '', password: '' })
const confirmPassword = ref('')
const loading = ref(false)
const errors = ref({})
const problem = ref('')
watch(
  () => route.query.role,
  (role) => {
    form.role = roles.some((option) => option.value === role) ? role : 'ROLE_ELDER'
  },
  { immediate: true }
)

function clearPasswordErrors() {
  errors.value.password = ''
  errors.value.confirmPassword = ''
}

function validate() {
  form.username = form.username.trim()
  form.name = form.name.trim()
  form.phone = form.phone.trim()
  const result = {}
  if (form.username.length < 3 || form.username.length > 20)
    result.username = '请输入 3 至 20 个字符的用户名'
  if (!form.name) result.name = '请填写姓名'
  if (!/^\d{11}$/.test(form.phone)) result.phone = '请输入 11 位手机号'
  if (!form.password.trim() || form.password.length < 6 || form.password.length > 20)
    result.password = '密码需为 6 至 20 个字符，不能全是空格'
  if (!confirmPassword.value) result.confirmPassword = '请再次输入密码'
  else if (form.password !== confirmPassword.value)
    result.confirmPassword = '两次密码不同，请重新输入'
  errors.value = result
  const validEmail = !withEmail.value || verifier.value?.validate()
  return Object.keys(result).length === 0 && validEmail
}

async function handleRegister(event) {
  if (loading.value) return
  problem.value = ''
  const element = event.currentTarget
  if (!validate()) {
    await nextTick()
    element.querySelector('[aria-invalid=true]')?.focus()
    return
  }
  loading.value = true
  const submittedName = form.username
  try {
    await register({
      ...form,
      ...(withEmail.value ? { email: email.value, emailCode: emailCode.value } : {})
    })
    prepareLogin(submittedName)
    if (await router.replace('/login')) prepareLogin('')
  } catch (error) {
    prepareLogin('')
    const status = error.response?.status
    if (status === 400 || status === 409 || status === 429) {
      if (error.message?.includes('手机号已注册'))
        errors.value.phone = '该手机号已注册，请直接登录。'
      else if (error.message?.includes('用户名已存在'))
        errors.value.username = '该用户名已存在，请换一个。'
      else problem.value = error.message || '注册信息有误，请核对后重试。'
      await nextTick()
      element.querySelector('[aria-invalid=true]')?.focus()
    } else if (!navigator.onLine || error.code === 'ERR_NETWORK')
      problem.value = '暂时无法连接，请检查网络后再试。'
    else problem.value = '注册暂时不可用，请稍后重试。'
  } finally {
    loading.value = false
  }
}
</script>
<style scoped>
.mail-choice {
  display: flex;
  gap: 10px;
  align-items: center;
  min-height: 44px;
  cursor: pointer;
  font-weight: 650;
}
.mail-choice input {
  width: 19px;
  height: 19px;
  accent-color: var(--site-brand);
}
</style>
