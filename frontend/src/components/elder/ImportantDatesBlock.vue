<template>
  <el-card class="important-dates-card" shadow="hover">
    <template #header>
      <span class="important-dates-header">
        <el-icon><i-ep-Calendar /></el-icon>
        重要日子
      </span>
      <el-button v-if="editable" type="primary" size="small" @click="openDialog">添加</el-button>
    </template>
    <div v-loading="loading" class="important-dates-body">
      <div v-if="failed" role="alert">
        暂时无法读取重要日子
        <el-button @click="load">重试</el-button>
      </div>
      <el-empty
        v-else-if="!loading && items.length === 0"
        :description="emptyHelper ? undefined : emptyDescription"
        :image-size="56"
      >
        <template v-if="emptyHelper" #description>
          <div class="important-dates-empty-copy">
            <strong>{{ emptyDescription }}</strong>
            <p>{{ emptyHelper }}</p>
          </div>
        </template>
      </el-empty>
      <ul v-else class="important-dates-list">
        <li v-for="row in items" :key="row.id" class="important-dates-item">
          <div class="important-dates-main">
            <strong>{{ row.title }}</strong>
            <span class="important-dates-sub">{{ row.dateLabel }}</span>
          </div>
          <div class="important-dates-meta">
            <el-tag
              :type="
                row.daysUntilNext === 0 ? 'success' : row.daysUntilNext < 0 ? 'info' : 'warning'
              "
              size="small"
            >
              {{ formatDaysLabel(row) }}
            </el-tag>
            <el-button v-if="editable" type="danger" link size="small" @click="remove(row)">
              删除
            </el-button>
          </div>
        </li>
      </ul>
    </div>

    <el-dialog
      v-model="dialogVisible"
      title="添加重要日子"
      :close-on-click-modal="false"
      :close-on-press-escape="!saving"
      :show-close="!saving"
      width="min(94vw,490px)"
      @closed="resetForm"
    >
      <el-form
        label-position="top"
        :disabled="saving"
        @submit.prevent="submit"
        @input="problem = ''"
      >
        <el-form-item label="名称">
          <el-input
            v-model="form.title"
            maxlength="100"
            placeholder="例如生日、结婚纪念日"
            show-word-limit
          />
        </el-form-item>
        <el-form-item label="月 / 日">
          <div class="important-dates-md">
            <el-input-number v-model="form.eventMonth" :min="1" :max="12" />
            <span>月</span>
            <el-input-number v-model="form.eventDay" :min="1" :max="31" />
            <span>日</span>
          </div>
        </el-form-item>
        <el-form-item label="仅一次">
          <el-switch v-model="form.onlyOnce" active-text="指定年份" inactive-text="每年重复" />
        </el-form-item>
        <el-form-item v-if="form.onlyOnce" label="年份">
          <el-input-number v-model="form.eventYear" :min="1900" :max="2100" />
        </el-form-item>
        <p v-if="problem" role="alert" class="field-issue">{{ problem }}</p>
      </el-form>
      <template #footer>
        <el-button :disabled="saving" @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submit">保存</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<script setup>
import { ref, watch } from 'vue'
import { createImportantDate, deleteImportantDate, getImportantDates } from '@/api/family'
import { message, confirmDialog } from '@/utils/feedback'

const props = defineProps({
  elderId: { type: [Number, String], required: true },
  editable: { type: Boolean, default: false },
  emptyDescription: { type: String, default: '还没有记录重要日子' },
  emptyHelper: { type: String, default: '点「添加」记下生日或纪念日。' }
})

const items = ref([])
let version = 0
const failed = ref(false),
  saving = ref(false)
const loading = ref(false)
const dialogVisible = ref(false)
const problem = ref('')
const form = ref({
  title: '',
  eventMonth: 1,
  eventDay: 1,
  onlyOnce: false,
  eventYear: new Date().getFullYear()
})

function formatDaysLabel(row) {
  const d = row.daysUntilNext
  if (d === 0) return '就是今天'
  if (d < 0) return `已过去 ${-d} 天`
  return `还有 ${d} 天`
}

async function load() {
  if (props.elderId == null || props.elderId === '') {
    items.value = []
    return
  }
  const current = ++version
  failed.value = false
  items.value = []
  loading.value = true
  try {
    const res = await getImportantDates(props.elderId, {
      skipLoading: true,
      skipErrorMessage: true
    })
    if (current !== version) return
    items.value = Array.isArray(res) ? res : []
  } catch {
    if (current !== version) return
    failed.value = true
    items.value = []
  } finally {
    if (current === version) loading.value = false
  }
}

function openDialog() {
  resetForm()
  dialogVisible.value = true
}

function resetForm() {
  problem.value = ''
  form.value = {
    title: '',
    eventMonth: 1,
    eventDay: 1,
    onlyOnce: false,
    eventYear: new Date().getFullYear()
  }
}

async function submit() {
  if (saving.value) return
  const t = form.value.title.trim()
  if (!t) {
    problem.value = '请填写这个日子的名称。'
    return
  }
  const { eventMonth, eventDay, eventYear, onlyOnce } = form.value
  if (
    !eventMonth ||
    !eventDay ||
    (onlyOnce && !eventYear) ||
    eventDay > new Date(onlyOnce ? eventYear : 2000, eventMonth, 0).getDate()
  ) {
    problem.value = '请核对日期，确认这个月有这一天。'
    return
  }
  problem.value = ''
  saving.value = true
  try {
    await createImportantDate(
      {
        userId: Number(props.elderId),
        title: t,
        eventMonth: form.value.eventMonth,
        eventDay: form.value.eventDay,
        eventYear: form.value.onlyOnce ? form.value.eventYear : null
      },
      { skipErrorMessage: true }
    )
    dialogVisible.value = false
    message.success('重要日子已保存')
    await load()
  } catch (err) {
    problem.value = err.message || '暂时无法保存，填写的内容已保留。'
  } finally {
    saving.value = false
  }
}

async function remove(row) {
  try {
    await confirmDialog(
      '确定删除「' + row.title + '」（' + row.dateLabel + '）吗？',
      '删除重要日子',
      { confirmButtonText: '确认删除' }
    )
  } catch {
    return
  }
  try {
    await deleteImportantDate(row.id, { skipErrorMessage: true })
    message.success('重要日子已删除')
    await load()
  } catch (err) {
    message.error(err.message || '删除失败，请重试。')
  }
}

watch(
  () => props.elderId,
  () => {
    load()
  },
  { immediate: true }
)
</script>

<style scoped>
.important-dates-card :deep(.el-card__header) {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}
.important-dates-header {
  display: inline-flex;
  align-items: center;
  gap: 8px;
  font-weight: 700;
}
.important-dates-body {
  min-height: 48px;
  text-align: left;
}
.important-dates-empty-copy strong,
.important-dates-empty-copy p {
  display: block;
  margin: 0;
}
.important-dates-empty-copy p {
  margin-top: 5px;
  color: var(--ds-muted);
  font-size: 16px;
}
.important-dates-list {
  list-style: none;
  margin: 0;
  padding: 0;
}
.important-dates-item {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 12px;
  padding: 10px 0;
  border-bottom: 1px solid var(--el-border-color-lighter);
}
.important-dates-item:last-child {
  border-bottom: none;
}
.important-dates-main {
  display: flex;
  flex-direction: column;
  gap: 4px;
  min-width: 0;
}
.important-dates-sub {
  font-size: 16px;
  color: var(--el-text-color-secondary);
}
.important-dates-meta {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}
.important-dates-md {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.important-dates-item,
.important-dates-meta {
  flex-wrap: wrap;
  overflow-wrap: anywhere;
}
.important-dates-md :deep(.el-input-number) {
  width: 120px;
}
.important-dates-header {
  font-size: 21px;
}
</style>
