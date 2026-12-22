// Pass the name to the next login form in this tab only. Never include it in URLs or storage.
let registeredName = ''

export function prepareLogin(username) {
  registeredName = username
}

export function loginDefaults(rememberedName) {
  const newName = registeredName
  registeredName = ''
  return {
    username: newName || rememberedName || '',
    registered: Boolean(newName),
    remember: !newName && Boolean(rememberedName)
  }
}

// The settings endpoint returns null for expired and consumed backup codes.
export function needsRecoverySetup(settings) {
  return (
    typeof settings?.mailAvailable === 'boolean' &&
    settings.backupExpiresAt === null &&
    !(settings.mailAvailable && settings.email)
  )
}
