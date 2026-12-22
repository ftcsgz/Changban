<template>
  <p v-if="chartError" role="status">暂时无法显示曲线，可查看下方的记录明细。</p>
  <p v-else class="chart-note">各次测量按记录顺序等距排列。</p>
  <div v-show="!chartError" class="health-trend-chart" :style="{ height: chartHeight }">
    <canvas ref="canvasRef" role="img" aria-label="测量变化图，具体数值见记录明细"></canvas>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { loadChart } from '@/utils/loadChart'

const props = defineProps({
  records: {
    type: Array,
    default: () => []
  },
  healthType: {
    type: String,
    required: true,
    validator: (value) => ['BP', 'GLUCOSE', 'HEART_RATE'].includes(value)
  },
  elderMode: {
    type: Boolean,
    default: false
  },
  height: {
    type: [Number, String],
    default: 320
  }
})

const chartError = ref(false)
const canvasRef = ref(null)
const chartHeight = computed(() =>
  typeof props.height === 'number' ? `${props.height}px` : props.height
)

let chartInstance = null
let renderVersion = 0
let mounted = false

function destroyChart() {
  if (chartInstance) {
    chartInstance.destroy()
    chartInstance = null
  }
}

function buildChartData(records, healthType) {
  const labels = records.map((record) => record.recordDate)
  let datasets

  if (healthType === 'BP') {
    datasets = [
      {
        label: '收缩压',
        data: records.map((record) => record.systolic),
        borderColor: '#1b7053',
        backgroundColor: 'rgba(255,140,66,0.1)',
        yAxisID: 'y',
        pointRadius: 5,
        pointHoverRadius: 7
      },
      {
        label: '舒张压',
        data: records.map((record) => record.diastolic),
        borderColor: '#b07632',
        backgroundColor: 'rgba(29,78,111,0.1)',
        yAxisID: 'y',
        pointRadius: 5,
        pointHoverRadius: 7
      }
    ]
  } else {
    const isGlucose = healthType === 'GLUCOSE'
    datasets = [
      {
        label: isGlucose ? '血糖 (mmol/L)' : '心率 (bpm)',
        data: records.map((record) => record.value),
        borderColor: '#4a7a9c',
        backgroundColor: 'rgba(74,122,156,0.1)',
        yAxisID: 'y',
        pointRadius: 5,
        pointHoverRadius: 7
      }
    ]
  }

  return { labels, datasets }
}

function unitForHealthType(healthType) {
  if (healthType === 'BP') return 'mmHg'
  if (healthType === 'GLUCOSE') return 'mmol/L'
  return 'bpm'
}

function axisTitleForHealthType(healthType) {
  if (healthType === 'BP') return '血压 (mmHg)'
  if (healthType === 'GLUCOSE') return '血糖 (mmol/L)'
  return '心率 (bpm)'
}

async function renderChart() {
  const version = ++renderVersion
  const records = Array.isArray(props.records) ? props.records : []
  const healthType = props.healthType

  if (!mounted || !canvasRef.value || records.length === 0) {
    destroyChart()
    return
  }

  const context = canvasRef.value.getContext('2d')
  chartError.value = !context
  if (!context) return

  try {
    const { default: Chart } = await loadChart()
    if (!mounted || version !== renderVersion || !canvasRef.value) return

    destroyChart()
    const { labels, datasets } = buildChartData(records, healthType)
    const unit = unitForHealthType(healthType)
    const fontSize = props.elderMode ? 16 : 12

    chartInstance = new Chart(context, {
      type: 'line',
      data: { labels, datasets },
      options: {
        responsive: true,
        maintainAspectRatio: false,
        plugins: {
          legend: {
            position: 'top',
            labels: {
              font: { size: fontSize }
            }
          },
          tooltip: {
            enabled: true,
            callbacks: {
              label(context) {
                let label = context.dataset.label || ''
                if (label) label += ': '
                if (context.parsed.y !== null) label += `${context.parsed.y} ${unit}`
                return label
              }
            }
          }
        },
        scales: {
          y: {
            beginAtZero: false,
            title: {
              display: true,
              text: axisTitleForHealthType(healthType),
              font: {
                size: props.elderMode ? 16 : 14,
                weight: 'bold'
              }
            },
            ticks: {
              font: { size: props.elderMode ? 14 : 12 }
            }
          },
          x: {
            ticks: {
              font: { size: props.elderMode ? 14 : 12 }
            }
          }
        }
      }
    })
  } catch (error) {
    if (mounted && version === renderVersion) chartError.value = true
    console.error('Health trend chart render failed', error)
  }
}

onMounted(() => {
  mounted = true
  void renderChart()
})

watch(
  () => [props.records, props.healthType, props.elderMode, props.height],
  () => {
    void renderChart()
  },
  { deep: true }
)

onBeforeUnmount(() => {
  mounted = false
  renderVersion += 1
  destroyChart()
})
</script>

<style scoped>
.chart-note {
  color: #456456;
  margin: 0 0 8px;
  font-size: 1rem;
  line-height: 1.5;
}
.health-trend-chart {
  position: relative;
  width: 100%;
}
</style>
