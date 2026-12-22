<template>
  <div class="elder-page profile">
    <h1>我的家人和设置</h1>
    <div class="columns">
      <ElderFamilySection class="surface" />
      <aside class="surface">
        <h2>使用偏好</h2>
        <label class="setting">
          <strong>简化首页</strong>
          <el-switch
            :model-value="uiMode.elderSimpleHome"
            size="large"
            aria-label="简化首页"
            @change="uiMode.setElderSimpleHome"
          />
        </label>
        <p>保留报平安、站内求助和今日安排，隐藏天气与生活摘要，折叠留言板。</p>
        <router-link to="/elder/home">
          查看首页
          <el-icon><i-ep-ArrowDown style="transform: rotate(-90deg)" /></el-icon>
        </router-link>
        <router-link to="/elder/service#contacts">
          管理紧急联系人
          <el-icon><i-ep-Phone /></el-icon>
        </router-link>
      </aside>
    </div>
  </div>
</template>
<script setup>
import ElderFamilySection from '@/components/elder/profile/ElderFamilySection.vue'
import { uiMode } from '@/utils/uiTools'
</script>
<style scoped>
.profile {
  display: grid;
  gap: 20px;
}
.columns {
  display: grid;
  gap: 24px;
  grid-template-columns: 1.65fr 1fr;
  align-items: start;
}
.setting,
a {
  display: flex;
  align-items: center;
  justify-content: space-between;
  min-height: 54px;
  cursor: pointer;
}
.setting {
  margin-top: 12px;
}
p {
  color: var(--ds-muted);
  font-size: 16px;
  margin-bottom: 18px;
}
a {
  border-top: 1px solid var(--ds-line);
  font-weight: 600;
  color: var(--ds-accent);
}
@media (max-width: 820px) {
  .columns {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
