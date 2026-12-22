/**
 * 按需加载 Chart.js，避免首屏打入大体积图表库。
 */
let chartPromise = null

export function loadChart() {
  if (!chartPromise) {
    chartPromise = import('chart.js/auto')
  }
  return chartPromise
}
