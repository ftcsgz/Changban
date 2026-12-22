<template>
  <AuthShell>
    <form
      class="auth-form auth-login"
      novalidate
      :aria-busy="loading"
      @submit.prevent="handleLogin"
    >
      <p v-if="route.query.expired === '1'" class="auth-warning" role="status">
        登录已过期，请重新登录。
      </p>
      <p
        v-else-if="defaults.registered && username === defaults.username"
        class="auth-hint"
        role="status"
      >
        注册成功，用户名已填好。请输入刚设置的密码。
      </p>
      <div class="auth-field">
        <label for="username">用户名</label>
        <input
          id="username"
          v-model="username"
          name="username"
          placeholder="请输入用户名"
          autocomplete="username"
          autocapitalize="none"
          spellcheck="false"
          maxlength="64"
          required
          :aria-invalid="!!errors.username"
          :aria-describedby="errors.username ? 'username-error' : undefined"
          @input="errors.username = ''"
        />
        <p v-if="errors.username" id="username-error" class="auth-field-error">
          {{ errors.username }}
        </p>
      </div>
      <PasswordField v-model="password" :error="errors.password" @edit="errors.password = ''" />
      <div class="auth-options">
        <label>
          <input v-model="rememberMe" type="checkbox" @change="updateRememberedName" />
          记住用户名
        </label>
        <RouterLink class="site-link" to="/recovery">忘记密码？</RouterLink>
      </div>
      <p v-if="rememberMe" class="auth-fineprint" role="status">
        勾选后，退出登录仍会保留用户名。共用设备请取消勾选。
      </p>
      <p v-if="problem" role="alert" class="auth-warning">{{ problem }}</p>
      <button class="site-button auth-submit" type="submit" :disabled="loading">
        {{ loading ? '正在登录…' : '登录' }}
      </button>
    </form>
    <p class="auth-switch">
      <RouterLink class="site-link" to="/recovery?account=1">找回用户名</RouterLink>
      · 还没有账号？
      <RouterLink class="site-link" to="/register">注册账号</RouterLink>
    </p>
  </AuthShell>
</template>
<script setup>
import { ref, nextTick } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { login } from '@/api/auth'
import { uiMode } from '@/utils/uiTools'
import { clearSession } from '@/utils/storagePrefs'
import AuthShell from '@/components/auth/AuthShell.vue'
import { loginDefaults } from '@/components/auth/loginFlow'
import PasswordField from '@/components/auth/PasswordField.vue'

const router = useRouter()
const route = useRoute()
const defaults = loginDefaults(localStorage.getItem('rememberedUsername'))
const username = ref(defaults.username)
const rememberMe = ref(defaults.remember)
const password = ref('')
const loading = ref(false)
const errors = ref({})
const problem = ref('')

function updateRememberedName() {
  if (!rememberMe.value) localStorage.removeItem('rememberedUsername')
}

function getDestination(role) {
  const redirect = route.query.redirect
  if (typeof redirect === 'string' && /^\/(elder|family)\//.test(redirect)) {
    const target = router.resolve(redirect)
    if (target.meta.requiresAuth && target.meta.role === role) return target.fullPath
  }
  return role === 'ROLE_ELDER' ? '/elder/home' : '/family/home'
}

async function handleLogin(event) {
  if (loading.value) return
  const form = event.currentTarget
  problem.value = ''
  username.value = username.value.trim()
  errors.value = {
    username: username.value ? '' : '请输入用户名',
    password: password.value ? '' : '请输入密码'
  }
  if (errors.value.username || errors.value.password) {
    await nextTick()
    form.querySelector('[aria-invalid=true]')?.focus()
    return
  }
  loading.value = true
  const submittedName = username.value
  try {
    const res = await login({ username: submittedName, password: password.value })
    if (!res?.token || !res.id || !['ROLE_ELDER', 'ROLE_FAMILY'].includes(res.role)) {
      problem.value = '暂时无法确认账号身份，请稍后重试。'
      return
    }
    clearSession()
    localStorage.setItem('authToken', res.token)
    localStorage.setItem('userRole', res.role)
    localStorage.setItem('userName', res.name || submittedName)
    localStorage.setItem('userId', res.id)
    if (rememberMe.value) localStorage.setItem('rememberedUsername', submittedName)
    else updateRememberedName()
    uiMode.setByRole(res.role)
    await router.replace(getDestination(res.role))
  } catch (error) {
    const status = error.response?.status
    if (status === 400 || status === 401)
      problem.value = '用户名或密码有误。请用注册时的用户名登录，手机号用于绑定家人。'
    else if (!navigator.onLine || error.code === 'ERR_NETWORK')
      problem.value = '暂时无法连接，请检查网络后再试。'
    else problem.value = '登录暂时不可用，请稍后重试。'
  } finally {
    loading.value = false
  }
}
</script>
