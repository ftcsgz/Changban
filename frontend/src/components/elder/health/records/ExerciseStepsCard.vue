<template>
  <LifeRecordCard
    class="exercise-steps-card"
    kind="steps"
    :read="getExerciseLogs"
    :write="createExerciseLog"
  />
</template>

<script setup>
import { createExerciseLog, getExerciseLogs } from '@/api/health'
import LifeRecordCard from './LifeRecordCard.vue'
</script>
