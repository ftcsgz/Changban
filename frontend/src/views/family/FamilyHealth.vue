<template>
  <FamilyHeader id="weekly" v-slot="{ elder, insight, busy, error, refresh }" title="父母健康">
    <WeeklyReport :key="'weekly-' + elder.id" :elder-id="elder.id" :elder-name="elder.name" />
    <div v-if="busy" class="family-panel" aria-busy="true"><el-skeleton :rows="3" animated /></div>
    <div v-else-if="error || !insight" class="family-alert" role="alert">
      {{ error || '暂时无法读取记录。' }}
      <el-button @click="refresh">重新加载</el-button>
    </div>
    <template v-else>
      <FamilyHealthStatusSummary :insight="insight" @refresh="refresh" />
      <FamilyHealthOverview :key="elder.id" :elder="elder" :snapshot="insight.dailySnapshot" />
    </template>
    <HealthTrendCard :key="'trend-' + elder.id" :elder-id="elder.id" />
  </FamilyHeader>
</template>
<script setup>
import FamilyHeader from '@/components/family/home/FamilyHeader.vue'
import WeeklyReport from '@/components/report/WeeklyReport.vue'
import FamilyHealthOverview from '@/components/family/health/FamilyHealthOverview.vue'
import FamilyHealthStatusSummary from '@/components/family/health/FamilyHealthStatusSummary.vue'
import HealthTrendCard from '@/components/family/health/HealthTrendCard.vue'
</script>
