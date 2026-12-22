<template>
  <section class="family-panel health-overview">
    <header class="family-panel-heading">
      <h2>
        <el-icon aria-hidden="true"><i-ep-Calendar /></el-icon>
        今日生活记录
      </h2>
      <span>点选项目查看历史记录</span>
    </header>
    <div class="health-overview__metrics">
      <FamilyHealthMetricItem
        v-for="(item, key) in metrics"
        :key="key"
        :label="item.label"
        :value="formatMetric(key, snapshot)"
        @view="detail = key"
      >
        <el-icon aria-hidden="true">
          <i-ep-Moon v-if="key === 'sleep'" />
          <i-ep-TrendCharts v-else-if="key === 'exercise'" />
          <i-ep-FirstAidKit v-else-if="key === 'spo2'" />
          <i-ep-Odometer v-else />
        </el-icon>
      </FamilyHealthMetricItem>
    </div>
    <FamilyHealthDetailsDrawer v-if="detail" :elder="elder" :detail="detail" @close="detail = ''" />
  </section>
</template>
<script setup>
import { ref } from 'vue'
import FamilyHealthDetailsDrawer from './FamilyHealthDetailsDrawer.vue'
import FamilyHealthMetricItem from './FamilyHealthMetricItem.vue'
import { metrics, formatMetric } from './records'
defineProps({
  snapshot: { type: Object, default: () => ({}) },
  elder: { type: Object, required: true }
})
const detail = ref('')
</script>
<style scoped>
.health-overview__metrics {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}
@media (max-width: 860px) {
  .health-overview__metrics {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 10px;
  }
}
@media (max-width: 355px) {
  .health-overview__metrics {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
