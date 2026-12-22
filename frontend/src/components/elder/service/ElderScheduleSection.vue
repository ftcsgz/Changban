<template>
  <section>
    <header>
      <h2>今日日程</h2>
      <el-button type="primary" @click="open()">新增日程</el-button>
    </header>
    <p v-if="schedulesLoading">正在加载…</p>
    <p v-else-if="error" role="alert">
      暂时无法读取今天的日程。
      <el-button @click="refresh">重试</el-button>
    </p>
    <p v-else-if="!todaySchedules.length">今天还没有安排，可以添加一件要办的事。</p>
    <ul v-else>
      <li
        v-for="row in todaySchedules"
        :key="row.id"
        v-focus-task="task"
        :data-task="'day-' + row.id"
        tabindex="-1"
      >
        <div>
          <time>{{ shortTime(row.scheduledTime) || '全天' }}</time>
          <strong>{{ row.title }}</strong>
        </div>
        <div>
          <el-tag v-if="row.completed" type="success">已完成</el-tag>
          <el-button v-else :disabled="busy" type="primary" plain @click="complete(row)">
            完成
          </el-button>
          <el-button text :disabled="busy" @click="open(row)">编辑</el-button>
          <el-button text type="danger" :disabled="busy" @click="remove(row)">删除</el-button>
        </div>
      </li>
    </ul>
    <el-dialog
      v-model="visible"
      :title="form.id ? '编辑日程' : '新增日程'"
      width="min(92vw, 420px)"
      :close-on-click-modal="false"
      :close-on-press-escape="!busy"
      :show-close="!busy"
    >
      <el-form label-position="top" :disabled="busy" @submit.prevent="save">
        <el-form-item label="今天要做的事" for="schedule-title">
          <el-input
            id="schedule-title"
            ref="titleInput"
            v-model="form.title"
            maxlength="200"
            placeholder="例如 晚饭后散步"
            :aria-invalid="!!titleError"
            :aria-describedby="titleError ? 'schedule-title-error' : undefined"
            @input="titleError = ''"
          />
          <p v-if="titleError" id="schedule-title-error" role="alert" class="form-error">
            {{ titleError }}
          </p>
        </el-form-item>
        <label>
          时间（留空表示全天）
          <input ref="timeInput" v-model="form.time" :disabled="busy" type="time" />
        </label>
        <p v-if="saveError" role="alert" class="form-error">{{ saveError }}</p>
      </el-form>
      <template #footer>
        <el-button :disabled="busy" @click="visible = false">取消</el-button>
        <el-button type="primary" :loading="busy" @click="save">保存日程</el-button>
      </template>
    </el-dialog>
  </section>
</template>
<script setup>
import { onMounted, ref } from 'vue'
import { useFamilyEvents } from '@/composables/useFamilyEvents'
import { useSchedule } from '@/composables/useSchedule'
import { updateSchedule, deleteSchedule } from '@/api/schedule'
import { confirmDialog } from '@/utils/feedback'
import { vFocusTask } from '@/utils/taskFocus'
import { shortTime } from '@/utils/day'
const props = defineProps({
  userId: { type: [String, Number], required: true },
  task: { type: String, default: '' },
  elderMode: Boolean
})
const { todaySchedules, schedulesLoading, loadTodaySchedules, addSchedule, finishSchedule } =
  useSchedule()
const form = ref({}),
  visible = ref(false),
  busy = ref(false),
  error = ref(false)
const titleInput = ref(null)
const timeInput = ref(null)
const titleError = ref('')
const saveError = ref('')
async function refresh() {
  error.value = false
  try {
    await loadTodaySchedules(props.userId)
  } catch {
    error.value = true
  }
}
function open(item) {
  titleError.value = ''
  saveError.value = ''
  form.value = { id: item?.id, title: item?.title || '', time: shortTime(item?.scheduledTime) }
  visible.value = true
}
async function run(task) {
  if (busy.value) return
  busy.value = true
  try {
    await task()
    visible.value = false
    await refresh()
  } catch (failure) {
    if (visible.value) saveError.value = failure.message || '日程保存失败，请重试。'
  } finally {
    busy.value = false
  }
}
function complete(item) {
  return run(() => finishSchedule(item.id))
}
async function remove(item) {
  try {
    await confirmDialog(
      `确定删除今天 ${shortTime(item.scheduledTime) || '全天'} 的「${item.title}」吗？`,
      '删除日程',
      { confirmButtonText: '确认删除' }
    )
  } catch {
    return
  }
  return run(() => deleteSchedule(item.id))
}
function save() {
  const { id, title, time } = form.value
  saveError.value = ''
  if (!title.trim()) {
    titleError.value = '请填写今天要做的事'
    titleInput.value?.focus()
    return
  }
  if (!timeInput.value.reportValidity()) return
  const payload = { title: title.trim(), scheduledTime: time || null }
  const config = { skipErrorMessage: true }
  return run(() =>
    id
      ? updateSchedule(id, { ...payload, clearScheduledTime: !time }, config)
      : addSchedule({ ...payload, userId: Number(props.userId) }, config)
  )
}
onMounted(refresh)
useFamilyEvents(['sync'], refresh)
</script>
<style scoped>
header,
li,
li > div {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
}
header {
  padding-bottom: 20px;
}
li {
  border-top: 1px solid var(--ds-line);
  padding: 14px 0;
}
li > div {
  max-width: 100%;
  gap: 8px;
  overflow-wrap: anywhere;
}
p {
  color: var(--ds-muted);
}
.form-error {
  color: #a83e2c;
  margin: 6px 0 0;
  font-size: 17px;
  line-height: 1.55;
  width: 100%;
  overflow-wrap: anywhere;
}
time {
  color: var(--ds-accent);
  margin-right: 8px;
  font-weight: 700;
}
input {
  display: block;
  min-height: 48px;
  width: 100%;
  border: 1px solid #c6d9cd;
  border-radius: 12px;
  padding: 8px;
  font-size: 17px;
}
</style>
