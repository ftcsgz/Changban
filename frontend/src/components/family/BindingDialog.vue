<template>
  <el-dialog
    v-model="visible"
    :title="asElder ? '绑定家人' : '绑定父母'"
    width="min(92vw,460px)"
    :show-close="!sending"
    :close-on-press-escape="!sending"
    :close-on-click-modal="false"
    @closed="reset"
  >
    <form id="family-bind-form" @submit.prevent="send">
      <label :for="inputId">{{ asElder ? '子女' : '父母' }}注册时的手机号</label>
      <el-input
        :id="inputId"
        v-model="phone"
        type="tel"
        inputmode="numeric"
        autocomplete="off"
        maxlength="11"
        placeholder="请输入 11 位手机号"
        :disabled="sending"
        :aria-invalid="!!error"
        aria-describedby="bind-hint"
        @input="error = ''"
      />
      <p v-if="error" class="bind-error" role="alert">{{ error }}</p>
      <p id="bind-hint">
        {{
          asElder
            ? '请核对手机号。对方同意后，就能查看您的健康记录、留言和求助，并管理用药提醒。'
            : '请核对手机号。父母同意后，您就能查看他们的健康记录、留言和求助，也能帮他们设置用药提醒。'
        }}
      </p>
    </form>
    <template #footer>
      <el-button :disabled="sending" @click="visible = false">取消</el-button>
      <el-button native-type="submit" form="family-bind-form" type="primary" :loading="sending">
        发送绑定请求
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { onBeforeUnmount, ref } from 'vue'
import { requestBindByElder, requestBindByFamily } from '@/api/family'
import { message } from '@/utils/feedback'

const { asElder } = defineProps({ asElder: Boolean })
const visible = defineModel({ type: Boolean, required: true })
const emit = defineEmits(['sent'])
const inputId = asElder ? 'bind-family-phone' : 'bind-parent-phone'
const phone = ref('')
const error = ref('')
const sending = ref(false)
const session = localStorage.getItem('authToken')
const scope = new AbortController()
const current = () => !scope.signal.aborted && session === localStorage.getItem('authToken')
onBeforeUnmount(() => scope.abort())

function reset() {
  phone.value = ''
  error.value = ''
}
async function send() {
  if (!current() || sending.value) return
  const number = phone.value.trim()
  if (!/^\d{11}$/.test(number)) {
    error.value = '手机号应为 11 位数字。'
    return
  }
  sending.value = true
  const options = { skipLoading: true, skipErrorMessage: true, signal: scope.signal }
  try {
    if (asElder) await requestBindByElder({ familyPhone: number }, options)
    else await requestBindByFamily({ elderPhone: number }, options)
    if (!current()) return
    visible.value = false
    message.success(
      asElder
        ? '已发出申请。请子女去「我的」查看「收到的申请」，核对后点「接受」。'
        : '已发出申请。请父母去「我的」查看「待确认的邀请」，核对后点「同意」。'
    )
    emit('sent')
  } catch (err) {
    if (current()) error.value = err.message || '申请未能发出，请稍后重试。'
  } finally {
    sending.value = false
  }
}
</script>

<style scoped>
form {
  display: grid;
  gap: 12px;
  color: var(--ds-text);
  font-size: 17px;
}
label {
  font-weight: 600;
}
form :deep(.el-input__wrapper) {
  min-height: 50px;
  font-size: 19px;
}
p {
  margin: 0;
  line-height: 1.65;
  color: var(--ds-muted);
}
.bind-error {
  color: #973b25;
}
</style>
