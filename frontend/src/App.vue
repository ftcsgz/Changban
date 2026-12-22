<template>
  <n-config-provider :theme-overrides="themeOverrides" :locale="zhCN">
    <el-config-provider :locale="elementLocale">
      <router-view v-slot="{ Component }">
        <transition name="page-fade" mode="out-in">
          <component :is="Component" />
        </transition>
      </router-view>
    </el-config-provider>
    <Teleport to="body">
      <div
        v-if="loadingState.visible"
        class="fixed inset-0 z-[9998] flex items-center justify-center bg-white/60 backdrop-blur-[2px]"
        aria-busy="true"
        role="status"
      >
        <n-spin size="large" description="加载中…" />
      </div>
    </Teleport>
  </n-config-provider>
</template>

<script setup>
import elementLocale from 'element-plus/es/locale/lang/zh-cn'
import { zhCN } from 'naive-ui'
import { loadingState } from '@/utils/loadingService'

const themeOverrides = {
  common: {
    primaryColor: '#2f7d5c',
    primaryColorHover: '#3d9a72',
    primaryColorPressed: '#256b4f',
    borderRadius: '12px',
    fontSize: '15px',
    fontSizeMedium: '15px',
    heightMedium: '40px',
    bodyColor: '#f4f7f5'
  },
  Card: {
    borderRadius: '18px',
    paddingMedium: '20px'
  },
  Button: {
    borderRadiusMedium: '12px',
    heightLarge: '46px'
  },
  Input: {
    borderRadius: '10px',
    heightLarge: '46px'
  }
}
</script>

<style>
.page-fade-enter-active,
.page-fade-leave-active {
  transition: opacity 0.22s ease;
}

.page-fade-enter-from,
.page-fade-leave-to {
  opacity: 0;
}

@media (prefers-reduced-motion: reduce) {
  .page-fade-enter-active,
  .page-fade-leave-active {
    transition: none;
  }
}
</style>
