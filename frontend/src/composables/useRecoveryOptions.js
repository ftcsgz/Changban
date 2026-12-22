import { computed, onMounted, onScopeDispose, ref } from 'vue'
import { recoveryOptions } from '@/api/recovery'

export function useRecoveryOptions() {
  const mailState = ref('checking')
  const mailNote = computed(
    () =>
      ({
        checking: '正在读取找回方式…',
        enabled: '',
        disabled: '本站未启用邮箱找回。',
        unavailable: '暂时无法确认邮箱服务，仍可使用备用恢复码。'
      })[mailState.value]
  )
  const controller = new AbortController()
  let timeout
  onMounted(async () => {
    timeout = setTimeout(() => controller.abort(), 4000)
    try {
      mailState.value = (await recoveryOptions(controller.signal)) ? 'enabled' : 'disabled'
    } catch {
      mailState.value = 'unavailable'
    } finally {
      clearTimeout(timeout)
    }
  })
  onScopeDispose(() => {
    clearTimeout(timeout)
    controller.abort()
  })
  return { mailState, mailNote }
}
