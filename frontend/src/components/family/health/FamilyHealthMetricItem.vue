<template>
  <button
    type="button"
    class="health-metric-item"
    :aria-label="label + ' ' + value + '，查看历史记录'"
    @click="$emit('view')"
  >
    <span>
      <slot />
      {{ label }}
    </span>
    <strong>{{ value }}</strong>
  </button>
</template>
<script setup>
defineProps({ label: { type: String, required: true }, value: { type: String, required: true } })
defineEmits(['view'])
</script>
<style scoped>
.health-metric-item {
  background: #f2f7f3;
  border: 1px solid transparent;
  border-radius: 16px;
  padding: clamp(13px, 1.6vw, 20px);
  display: grid;
  align-content: start;
  gap: 14px;
  text-align: left;
  cursor: pointer;
  min-width: 0;
}
.health-metric-item:nth-child(even) {
  background: #faf7ef;
}
.health-metric-item:hover {
  border-color: var(--ds-accent);
}
.health-metric-item span {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 16px;
  color: var(--ds-accent-hover);
  font-weight: 650;
}
.health-metric-item:nth-child(even) span {
  color: #835921;
}
.health-metric-item strong {
  font-size: clamp(17px, 1.8vw, 22px);
  font-weight: 750;
  line-height: 1.4;
  color: var(--ds-text);
  overflow-wrap: anywhere;
}
</style>
