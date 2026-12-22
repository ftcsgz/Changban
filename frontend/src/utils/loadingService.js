import { reactive } from 'vue'

/** 与 axios 拦截器配合的全屏加载遮罩（替代 Element Loading） */
export const loadingState = reactive({
  count: 0,
  visible: false
})

let loadingTimer = null

export function beginLoading() {
  loadingState.count++
  if (loadingState.count === 1) {
    loadingTimer = setTimeout(() => {
      loadingTimer = null
      if (loadingState.count > 0) loadingState.visible = true
    }, 300)
  }
}

export function endLoading(config) {
  if (config?.skipLoading) return
  loadingState.count = Math.max(0, loadingState.count - 1)
  if (loadingState.count === 0) {
    if (loadingTimer) {
      clearTimeout(loadingTimer)
      loadingTimer = null
    }
    loadingState.visible = false
  }
}
