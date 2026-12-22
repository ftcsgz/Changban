import { createDiscreteApi } from 'naive-ui'
import { h } from 'vue'

const discrete = createDiscreteApi(['message', 'dialog'], {
  configProviderProps: {
    themeOverrides: {
      common: {
        primaryColor: '#1b7053',
        primaryColorHover: '#216b52',
        primaryColorPressed: '#124831',
        borderRadius: '12px',
        fontSize: '16px',
        heightMedium: '44px'
      }
    }
  }
})

export const message = discrete.message
const dialog = discrete.dialog

/**
 * 确定 resolve，取消 reject('cancel')
 */
export function confirmDialog(content, title = '提示', options = {}) {
  return new Promise((resolve, reject) => {
    const signal = options.signal
    if (signal?.aborted) {
      reject('cancel')
      return
    }
    let settled = false
    let confirmAfterLeave = false
    let instance
    const settle = (confirmed) => {
      if (settled) return
      settled = true
      signal?.removeEventListener('abort', abort)
      if (confirmed) resolve('confirm')
      else reject('cancel')
    }
    const abort = () => {
      settle(false)
      instance?.destroy()
    }
    instance = dialog.warning({
      title,
      content: () =>
        typeof content === 'string'
          ? h(
              'div',
              {
                class: 'whitespace-pre-wrap text-base leading-relaxed',
                style: { overflowWrap: 'anywhere' }
              },
              content
            )
          : content,
      positiveText: options.confirmButtonText || '确定',
      negativeText: options.cancelButtonText || '取消',
      maskClosable: options.closeOnClickModal !== false,
      onPositiveClick: () => {
        // A destination on the current page must receive focus after the dialog releases it.
        if (options.waitForClose) confirmAfterLeave = true
        else settle(true)
        return true
      },
      onAfterLeave: () => settle(confirmAfterLeave),
      onNegativeClick: () => {
        settle(false)
        return true
      },
      onClose: () => {
        settle(false)
      },
      onMaskClick: () => {
        if (options.closeOnClickModal !== false) settle(false)
      },
      onEsc: () => settle(false)
    })
    signal?.addEventListener('abort', abort, { once: true })
  })
}
