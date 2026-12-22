<template>
  <div class="auth-field">
    <label :for="name">{{ label }}</label>
    <div class="password-row">
      <input
        :id="name"
        v-model="password"
        :name="name"
        :type="visible ? 'text' : 'password'"
        :placeholder="placeholder"
        :autocomplete="isNew ? 'new-password' : 'current-password'"
        :maxlength="isNew ? 20 : 128"
        :aria-invalid="!!error"
        :aria-describedby="error ? name + '-error' : undefined"
        required
        @input="$emit('edit')"
      />
      <button
        type="button"
        :aria-label="(visible ? '隐藏' : '显示') + label"
        :aria-controls="name"
        @click="visible = !visible"
      >
        {{ visible ? '隐藏' : '显示' }}
      </button>
    </div>
    <p v-if="error" :id="name + '-error'" class="auth-field-error">{{ error }}</p>
  </div>
</template>
<script setup>
import { ref } from 'vue'
defineProps({
  name: { type: String, default: 'password' },
  label: { type: String, default: '密码' },
  placeholder: { type: String, default: '请输入密码' },
  isNew: Boolean,
  error: { type: String, default: '' }
})
defineEmits(['edit'])
const password = defineModel({ type: String, required: true })
const visible = ref(false)
</script>
