<template>
  <div class="site-layout">
    <a href="#main-content" class="skip-link">跳到主要内容</a>
    <header class="site-header" @keydown.esc="closeMenu" @focusout="onFocusOut">
      <div class="site-container site-header__inner">
        <RouterLink class="site-brand" to="/" aria-label="常伴首页" @click="menuOpen = false">
          <img src="/favicon.svg" alt="" width="40" height="40" />
          <strong>常伴</strong>
        </RouterLink>
        <nav id="public-nav" class="site-nav" :class="{ 'is-open': menuOpen }" aria-label="主导航">
          <RouterLink
            v-for="item in navItems"
            :key="item.to"
            :to="item.to"
            @click="menuOpen = false"
          >
            {{ item.label }}
          </RouterLink>
        </nav>
        <div class="site-account">
          <RouterLink v-if="homePath" class="site-button" :to="homePath">进入首页</RouterLink>
          <template v-else>
            <RouterLink class="site-login" to="/login">登录</RouterLink>
            <RouterLink class="site-button" to="/register">注册</RouterLink>
          </template>
          <button
            ref="menuButton"
            class="site-menu"
            type="button"
            aria-controls="public-nav"
            :aria-expanded="menuOpen"
            :aria-label="menuOpen ? '关闭导航' : '展开导航'"
            @click="toggleMenu"
          >
            <span />
            <span />
            <span />
          </button>
        </div>
      </div>
    </header>
    <main id="main-content" tabindex="-1" class="site-main" @click="menuOpen = false">
      <router-view />
    </main>
    <footer class="site-footer">
      <div class="site-container site-footer__inner">
        <span>常伴 · 家庭健康与关怀</span>
        <nav aria-label="服务说明">
          <RouterLink to="/help">使用帮助</RouterLink>
          <RouterLink to="/privacy">隐私说明</RouterLink>
          <RouterLink to="/terms">服务条款</RouterLink>
        </nav>
      </div>
    </footer>
  </div>
</template>
<script setup>
import { computed, nextTick, ref, watch } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()
const menuOpen = ref(false)
const menuButton = ref(null)
const navItems = [
  { to: '/', label: '首页' },
  { to: '/about', label: '功能介绍' },
  { to: '/help', label: '帮助中心' }
]
const homePath = computed(() => {
  void route.fullPath
  if (!localStorage.getItem('authToken')) return null
  const role = localStorage.getItem('userRole')
  if (role === 'ROLE_ELDER') return '/elder/home'
  if (role === 'ROLE_FAMILY') return '/family/home'
  return null
})
watch(
  () => route.fullPath,
  () => {
    menuOpen.value = false
  }
)
function closeMenu() {
  if (!menuOpen.value) return
  menuOpen.value = false
  menuButton.value?.focus()
}
async function toggleMenu(event) {
  menuOpen.value = !menuOpen.value
  if (menuOpen.value && event.detail === 0) {
    await nextTick()
    document.querySelector('#public-nav a')?.focus()
  }
}
function onFocusOut(event) {
  if (event.relatedTarget && !event.currentTarget.contains(event.relatedTarget))
    menuOpen.value = false
}
</script>
<style scoped>
.skip-link {
  position: fixed;
  z-index: 100;
  top: 12px;
  left: 12px;
  padding: 8px 16px;
  color: #fff;
  background: var(--site-brand);
  border-radius: 10px;
  transform: translateY(calc(-100% - 20px));
}
.skip-link:focus {
  transform: none;
}
.site-header {
  position: sticky;
  top: 0;
  z-index: 40;
  border-bottom: 1px solid var(--site-border);
  background: var(--site-bg);
}
.site-header__inner,
.site-brand,
.site-nav,
.site-account,
.site-footer__inner,
.site-footer nav {
  display: flex;
  align-items: center;
}
.site-header__inner {
  min-height: 76px;
  gap: clamp(40px, 7vw, 96px);
}
.site-brand {
  gap: 10px;
  font-size: 26px;
  letter-spacing: 0.07em;
  line-height: 1.2;
  color: var(--site-brand-hover);
}
.site-brand img {
  border-radius: 12px;
}
.site-nav {
  gap: clamp(26px, 3vw, 46px);
}
.site-nav a,
.site-login,
.site-footer a {
  display: inline-flex;
  align-items: center;
  min-height: 44px;
  color: var(--site-text-muted);
  font-size: 16px;
  font-weight: 600;
}
.site-nav a {
  position: relative;
}
.site-nav a:hover,
.site-nav .router-link-exact-active,
.site-login:hover,
.site-footer a:hover {
  color: var(--site-brand);
}
.site-nav .router-link-exact-active::after {
  content: '';
  position: absolute;
  bottom: 0;
  left: 15%;
  width: 70%;
  height: 3px;
  border-radius: 3px;
  background: var(--site-brand);
}
.site-account {
  gap: 18px;
  margin-left: auto;
}
.site-login {
  padding: 0 10px;
  color: var(--site-brand-hover);
}
.site-account .site-button {
  min-height: 44px;
  padding-inline: 24px;
  font-size: 16px;
}
.site-menu {
  display: none;
}
.site-main {
  flex: 1;
  scroll-margin-top: 80px;
}
.site-main:focus {
  outline: none;
}
.site-footer {
  border-top: 1px solid var(--site-border);
  color: var(--site-text-muted);
  font-size: 15px;
}
.site-footer__inner {
  justify-content: space-between;
  gap: 8px;
  padding-block: 20px;
}
.site-footer nav {
  gap: 24px;
}
.site-footer a {
  font-size: 15px;
  font-weight: 500;
}
@media (max-width: 740px) {
  .site-header__inner {
    gap: 4px;
    min-height: 66px;
  }
  .site-brand {
    font-size: 23px;
    gap: 7px;
  }
  .site-brand img {
    width: 34px;
    height: 34px;
    border-radius: 10px;
  }
  .site-account {
    gap: 6px;
  }
  .site-account .site-button {
    min-height: 42px;
    padding-inline: 15px;
  }
  .site-login {
    padding: 0 7px;
  }
  .site-menu {
    display: grid;
    width: 44px;
    height: 44px;
    gap: 5px;
    place-content: center;
    border: 0;
    background: none;
    color: var(--site-text);
    cursor: pointer;
  }
  .site-menu span {
    height: 2px;
    width: 20px;
    background: currentColor;
    border-radius: 2px;
  }
  .site-menu[aria-expanded='true'] span:first-child {
    transform: translateY(7px) rotate(45deg);
  }
  .site-menu[aria-expanded='true'] span:nth-child(2) {
    opacity: 0;
  }
  .site-menu[aria-expanded='true'] span:last-child {
    transform: translateY(-7px) rotate(-45deg);
  }
  .site-nav {
    display: none;
    position: absolute;
    top: 100%;
    left: 0;
    right: 0;
    padding: 12px var(--site-gutter) 18px;
    background: var(--site-bg);
    border-bottom: 1px solid var(--site-border);
    box-shadow: 0 12px 22px rgba(30, 65, 50, 0.08);
  }
  .site-nav.is-open {
    display: grid;
    gap: 2px;
  }
  .site-nav a {
    padding-inline: 14px;
    min-height: 48px;
    border-radius: 12px;
  }
  .site-nav .router-link-exact-active {
    background: var(--site-brand-soft);
  }
  .site-nav .router-link-exact-active::after {
    display: none;
  }
  .site-footer__inner {
    flex-direction: column-reverse;
    gap: 2px;
    padding-block: 12px 22px;
  }
  .site-footer nav {
    gap: 18px;
  }
}
</style>
