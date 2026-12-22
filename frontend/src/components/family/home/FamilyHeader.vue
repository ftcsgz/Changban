<template>
  <div class="family-page">
    <header class="family-page-heading">
      <div>
        <p>{{ dateLabel }}</p>
        <h1>{{ title }}</h1>
      </div>
      <FamilyPicker
        v-if="selectedElder && !membersError"
        :elders="elders"
        :selected-id="selectedElder.id"
        @select="selectElder"
      />
    </header>

    <section v-if="loading" aria-busy="true" aria-label="正在读取家庭成员" class="family-panel">
      <el-skeleton :rows="3" animated />
    </section>
    <section v-else-if="membersError" role="alert" class="family-panel family-empty">
      <el-icon aria-hidden="true"><i-ep-Warning /></el-icon>
      <h2>未能获取家庭信息</h2>
      <p>{{ membersError }}</p>
      <el-button type="primary" @click="loadElders">重新加载</el-button>
    </section>
    <section v-else-if="!selectedElder" class="family-panel family-empty">
      <el-icon aria-hidden="true"><i-ep-Users /></el-icon>
      <h2>还没有绑定父母</h2>
      <p>
        绑定后，您就能查看父母的近况、接收求助，也能帮他们设置用药提醒。请用父母注册的手机号申请，或在「我的」确认邀请。
      </p>
      <RouterLink to="/family/profile" class="family-action">去绑定父母</RouterLink>
      <el-button text @click="loadElders">已确认，刷新列表</el-button>
    </section>
    <div v-if="selectedElder" :hidden="!!membersError || loading" class="family-content">
      <slot
        :elder="selectedElder"
        :insight="insight"
        :busy="insightLoading"
        :error="insightError"
        :refresh="loadInsight"
      />
    </div>
  </div>
</template>
<script setup>
import { computed, onMounted, onBeforeUnmount } from 'vue'
import { useCurrentDay, useFamilyEvents } from '@/composables/useFamilyEvents'
import { useFamilyCare } from '@/composables/useFamilyCare'
import FamilyPicker from '../FamilyPicker.vue'
const props = defineProps({
  title: { type: String, required: true },
  withInsight: { type: Boolean, default: true }
})
const {
  elders,
  selectedElder,
  loading,
  membersError,
  insight,
  insightLoading,
  insightError,
  loadElders,
  selectElder,
  onFamilyEvent,
  loadInsight
} = useFamilyCare({ withInsight: props.withInsight })
const today = useCurrentDay()
const dateFormat = new Intl.DateTimeFormat('zh-CN', {
  month: 'long',
  day: 'numeric',
  weekday: 'long'
})
const dateLabel = computed(() => dateFormat.format(new Date(today.value + 'T12:00:00')))
useFamilyEvents(['checkin', 'help', 'reminder', 'binding', 'sync'], onFamilyEvent)
function selectFromNotification(event) {
  if (Number.isSafeInteger(event.detail)) void selectElder(event.detail)
}
onMounted(() => {
  window.addEventListener('changban:select-elder', selectFromNotification)
  void loadElders()
})
onBeforeUnmount(() => window.removeEventListener('changban:select-elder', selectFromNotification))
</script>

<style scoped>
.family-content:not([hidden]) {
  display: contents;
}
.family-page-heading {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: 16px 28px;
}
.family-page-heading p {
  margin: 0 0 3px;
  color: var(--ds-muted);
  font-size: 16px;
  font-weight: 600;
}
.family-page-heading h1 {
  margin: 0;
  font-size: clamp(27px, 3vw, 34px);
  letter-spacing: 0.01em;
  line-height: 1.35;
  color: var(--ds-text);
}
.family-empty {
  text-align: center;
  display: grid;
  justify-items: center;
  gap: 14px;
  padding-block: clamp(40px, 8vh, 88px);
}
.family-empty > .el-icon {
  color: var(--ds-accent);
  background: #edf6f1;
  width: 66px;
  height: 66px;
  font-size: 32px;
  border-radius: 50%;
}
.family-empty h2,
.family-empty p {
  margin: 0;
}
.family-empty p {
  max-width: 440px;
  color: var(--ds-muted);
  line-height: 1.7;
}
@media (max-width: 600px) {
  .family-page-heading {
    flex-direction: column;
    align-items: stretch;
  }
}
</style>

<style src="../family.css"></style>
