<template>
  <div v-if="elders.length" class="family-picker" role="group" aria-label="选择家人">
    <button
      v-for="elder in elders"
      :key="elder.id"
      type="button"
      :class="{ active: elder.id === selectedId }"
      :aria-pressed="elder.id === selectedId"
      @click="$emit('select', elder.id)"
    >
      <span aria-hidden="true">{{ elder.name?.slice(0, 1) || '家' }}</span>
      {{ elder.name || '家人' }}
      <el-icon v-if="elder.id === selectedId" aria-hidden="true"><i-ep-CircleCheck /></el-icon>
    </button>
  </div>
</template>

<script setup>
defineProps({
  elders: { type: Array, required: true },
  selectedId: { type: [Number, String], required: true }
})
defineEmits(['select'])
</script>

<style scoped>
.family-picker {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  min-width: 0;
}
.family-picker button {
  display: flex;
  align-items: center;
  min-height: 48px;
  min-width: 0;
  overflow-wrap: anywhere;
  gap: 9px;
  padding: 6px 14px 6px 7px;
  border: 1px solid var(--ds-line);
  border-radius: 999px;
  background: var(--ds-surface);
  color: var(--ds-text);
  font-size: 16px;
  font-weight: 700;
  cursor: pointer;
}
.family-picker button span {
  display: grid;
  width: 32px;
  height: 32px;
  place-items: center;
  flex: none;
  border-radius: 50%;
  background: #edf4ef;
  color: var(--ds-accent-hover);
}
.family-picker button:hover {
  border-color: var(--ds-accent);
}
.family-picker button.active {
  border-color: var(--ds-accent);
  background: var(--ds-accent);
  color: #fff;
}
.family-picker button.active span {
  background: #fcf4dc;
  color: #78541e;
}
</style>
