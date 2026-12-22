<template>
  <LifeRecordCard class="spo2-log-card" kind="spo2" :read="getSpo2Logs" :write="createSpo2Log" />
</template>

<script setup>
import { createSpo2Log, getSpo2Logs } from '@/api/health'
import LifeRecordCard from './LifeRecordCard.vue'
</script>
