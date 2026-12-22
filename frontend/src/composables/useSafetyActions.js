import { ref, onBeforeUnmount } from 'vue'
import { useRouter } from 'vue-router'
import { getMyFamily } from '@/api/family'
import { createCheckin, createHelpLog } from '@/api/safety'
import { confirmDialog, message } from '@/utils/feedback'

export function useSafetyActions() {
  const router = useRouter()
  const busy = ref(false)
  const controller = new AbortController()
  const { signal } = controller
  onBeforeUnmount(() => controller.abort())
  async function send(kind, submit) {
    if (busy.value) return false
    busy.value = true
    const help = kind === 'help'
    try {
      const people = await getMyFamily({ signal })
      if (signal.aborted) return false
      if (help && !people?.length) {
        await confirmDialog(
          '还未绑定家人，暂时无人能查看求助。紧急时请直接打电话。',
          '求助暂时无法送达',
          {
            signal,
            confirmButtonText: '查看紧急联系人',
            waitForClose: true,
            cancelButtonText: '返回'
          }
        )
        if (signal.aborted) return false
        const destination = '/elder/service#contacts'
        if (router.currentRoute.value.fullPath === destination) {
          const contacts = document.getElementById('contacts')
          contacts?.focus({ preventScroll: true })
          contacts?.scrollIntoView({ block: 'start' })
        } else await router.push(destination)
        return false
      }
      const note = help
        ? '已绑定家人在线时会看到站内提示。不会发送短信或自动拨号，紧急时请直接打电话。'
        : people?.length
          ? '已绑定家人可在常伴查看今天的平安记录。'
          : '您还没有绑定家人，本次只在自己的账号中记录。'
      await confirmDialog(note, help ? '要向家人发起站内求助吗？' : '今天一切都好吗？', {
        signal,
        confirmButtonText: help ? '确认求助' : '确认报平安'
      })
      if (signal.aborted) return false
      if (submit) await submit()
      else if (help) await createHelpLog({})
      else await createCheckin({})
      if (signal.aborted) return false
      message.success(
        help
          ? '已发出站内求助，紧急时请直接打电话'
          : people?.length
            ? '已报平安，家人可在常伴查看'
            : '平安已记录，仅自己可见'
      )
      return true
    } catch (error) {
      if (error !== 'cancel' && !signal.aborted && error?.code === 'ERR_CANCELED')
        message.warning('已取消')
      return false
    } finally {
      busy.value = false
    }
  }
  return { busy, send }
}
