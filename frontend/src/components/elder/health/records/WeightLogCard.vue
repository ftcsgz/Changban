<template>
  <LifeRecordCard
    class="weight-log-card"
    kind="weightKg"
    :read="getWeightLogs"
    :write="createWeightLog"
  />
</template>

<script setup>
import { createWeightLog, getWeightLogs } from '@/api/health'
import LifeRecordCard from './LifeRecordCard.vue'
</script>
