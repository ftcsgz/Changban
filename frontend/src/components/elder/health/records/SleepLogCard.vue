<template>
  <LifeRecordCard
    class="sleep-log-card"
    kind="sleepMinutes"
    :read="getSleepLogs"
    :write="createSleepLog"
  />
</template>

<script setup>
import { createSleepLog, getSleepLogs } from '@/api/health'
import LifeRecordCard from './LifeRecordCard.vue'
</script>
