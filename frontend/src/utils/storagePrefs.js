const SESSION_KEYS = ['authToken', 'userRole', 'userId', 'userName']
const ACCOUNT_SCOPED_UI_KEYS = ['familySelectedElderId']

/**
 * 清理与当前账号绑定的会话和界面状态。“记住用户名”是用户显式选择，不在这里删除。
 */
export function clearSession() {
  try {
    ;[...SESSION_KEYS, ...ACCOUNT_SCOPED_UI_KEYS].forEach((key) => localStorage.removeItem(key))
  } catch {
    /* 无痕模式或存储不可用 */
  }
}
