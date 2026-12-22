<template>
  <div class="auth-page site-container">
    <div class="auth-split">
      <aside class="auth-visual" :class="{ 'auth-visual--register': register }" aria-hidden="true">
        <picture v-if="!imageFailed">
          <source media="(min-width: 881px)" :srcset="imageUrl" />
          <img :src="fallbackHero" width="860" height="1110" alt="" @error="imageFailed = true" />
        </picture>
        <img v-else class="auth-fallback" :src="fallbackHero" alt="" />
        <p>{{ register ? '和家人一起，记下日常。' : '一声平安，一份牵挂。' }}</p>
      </aside>
      <div class="auth-inner">
        <header class="auth-heading">
          <h1>{{ title || (register ? '注册账号' : '登录常伴') }}</h1>
          <p>
            {{
              description ||
              (register
                ? '父母和子女分别注册。请为正在注册的人选择身份。'
                : '请用注册时的用户名和密码登录。')
            }}
          </p>
        </header>
        <p v-if="!online" role="status" class="auth-warning">当前网络不可用，请检查网络连接。</p>
        <slot />
      </div>
    </div>
  </div>
</template>
<script setup>
import { onMounted, onUnmounted, ref } from 'vue'
import fallbackHero from '@/assets/landing/family-bind-guide.svg?url'
const props = defineProps({
  register: Boolean,
  title: { type: String, default: '' },
  description: { type: String, default: '' }
})
const imageUrl =
  import.meta.env.BASE_URL +
  (props.register ? 'images/register-hero.jpg' : 'images/home/hero-home.webp')
const imageFailed = ref(false)
const online = ref(navigator.onLine)
function updateNetwork() {
  online.value = navigator.onLine
}
onMounted(() => {
  window.addEventListener('online', updateNetwork)
  window.addEventListener('offline', updateNetwork)
})
onUnmounted(() => {
  window.removeEventListener('online', updateNetwork)
  window.removeEventListener('offline', updateNetwork)
})
</script>
