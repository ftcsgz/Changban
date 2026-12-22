<template>
  <figure class="weekly-trend" :data-trend="metric.key">
    <figcaption>{{ label }}（{{ metric.unit }}）</figcaption>
    <svg width="100%" height="66" aria-hidden="true">
      <line x1="0" x2="100%" y1="33" y2="33" stroke="#d3dfd8" stroke-dasharray="4 4" />
      <g v-for="(point, i) in points" :key="point.date">
        <line
          v-if="point.y != null && points[i - 1]?.y != null"
          :x1="points[i - 1].x"
          :y1="points[i - 1].y"
          :x2="point.x"
          :y2="point.y"
          stroke="currentColor"
          stroke-width="3"
          class="segment"
        />
      </g>
      <template v-for="point in points" :key="point.date">
        <circle v-if="point.y != null" :cx="point.x" :cy="point.y" r="4.5" fill="currentColor" />
      </template>
    </svg>
    <ol>
      <li v-for="point in points" :key="point.date">
        <b>{{ point.value ?? '—' }}</b>
        <time :datetime="point.date">{{ point.date.slice(5).replace('-', '/') }}</time>
      </li>
    </ol>
  </figure>
</template>

<script setup>
import { computed } from 'vue'
const props = defineProps({
  metric: { type: Object, required: true },
  label: { type: String, required: true }
})
const points = computed(() => {
  const series = props.metric.trend
  const values = series.map((p) => p.value).filter((v) => v != null)
  const low = Math.min(...values)
  const span = Math.max(...values) - low
  return series.map((point, i) => ({
    ...point,
    x: ((i + 0.5) / 7) * 100 + '%',
    y: point.value == null ? null : span ? 56 - ((point.value - low) / span) * 46 : 33
  }))
})
</script>

<style scoped>
.weekly-trend {
  min-width: 0;
  margin: 0;
  padding: 10px 0;
  border-top: 1px solid var(--ds-line);
  font-variant-numeric: tabular-nums;
}
.weekly-trend figcaption {
  font-weight: 650;
}
.weekly-trend svg {
  display: block;
  color: var(--ds-accent-hover);
}
.weekly-trend ol {
  display: grid;
  grid-template-columns: repeat(7, minmax(0, 1fr));
  text-align: center;
  font-size: 16px;
  padding: 0;
  list-style: none;
  margin: 0;
}
.weekly-trend time {
  display: block;
  color: var(--ds-muted);
  font-size: 14px;
}
</style>
