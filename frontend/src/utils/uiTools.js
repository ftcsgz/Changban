import { reactive } from 'vue'

// 界面模式状态管理
// 注意：模板里若写成 @xxx="uiMode.setElderSimpleHome"，回调会以无 this 的方式调用，
// 方法内不可用 this，须通过 uiMode 直接读写（见 Vue / Element Plus 事件传递）。
export const uiMode = reactive({
  /** 长辈端「简化首页」：大按钮优先，隐藏详细功能区 */
  elderSimpleHome: localStorage.getItem('elderSimpleHome') === 'true',

  setElderMode() {
    localStorage.setItem('uiMode', 'elder')
    document.documentElement.setAttribute('data-mode', 'elder')
  },

  setStandardMode() {
    localStorage.setItem('uiMode', 'standard')
    document.documentElement.setAttribute('data-mode', 'standard')
  },

  setElderSimpleHome(value) {
    uiMode.elderSimpleHome = !!value
    localStorage.setItem('elderSimpleHome', uiMode.elderSimpleHome ? 'true' : 'false')
  },

  setByRole(role) {
    if (role === 'ROLE_ELDER') {
      uiMode.setElderMode()
    } else {
      uiMode.setStandardMode()
    }
  },

  init() {
    const savedMode = localStorage.getItem('uiMode')
    if (savedMode) {
      document.documentElement.setAttribute('data-mode', savedMode)
    }
  }
})

// 语音播报工具
export const voiceHelper = {
  // 检查浏览器是否支持语音合成
  isSupported() {
    return Boolean(window.speechSynthesis && window.SpeechSynthesisUtterance)
  },

  // 语音播报文本
  speak(text, options = {}) {
    if (!this.isSupported()) {
      console.warn('浏览器不支持语音合成')
      return
    }

    const {
      rate = 0.9, // 语速稍慢，适合老人
      pitch = 1.0,
      volume = 1.0,
      lang = 'zh-CN'
    } = options

    // 停止当前播报
    window.speechSynthesis.cancel()

    const utterance = new SpeechSynthesisUtterance(text)
    utterance.rate = rate
    utterance.pitch = pitch
    utterance.volume = volume
    utterance.lang = lang

    // 选择中文语音（如果可用）
    const voices = window.speechSynthesis.getVoices()
    const zhVoice = voices.find((voice) => voice.lang.includes('zh'))
    if (zhVoice) {
      utterance.voice = zhVoice
    }

    window.speechSynthesis.speak(utterance)
  }
}
