<template>
  <FamilyHeader v-slot="{ elder }" title="家庭关怀" :with-insight="false">
    <div :key="elder.id" v-section="route.hash" class="care-content">
      <HelpCareCard id="help" :elder="elder" />
      <div class="care-workspace">
        <section id="medicine" class="family-panel" tabindex="-1" aria-label="用药提醒">
          <ElderReminderSection
            v-model:search-query="search"
            :user-id="elder.id"
            :elder-name="elder.name || '这位家人'"
            :elder-mode="false"
            compact-family-layout
            @reminder-delete-confirm-request="confirmReminderDelete($event, elder)"
          />
        </section>
        <ImportantDatesBlock
          :elder-id="elder.id"
          :editable="false"
          empty-description="暂无重要日子"
          empty-helper="父母添加的纪念日会显示在这里。"
        />
      </div>
    </div>
  </FamilyHeader>
</template>
<script setup>
import { ref } from 'vue'
import { useRoute } from 'vue-router'
import FamilyHeader from '@/components/family/home/FamilyHeader.vue'
import HelpCareCard from '@/components/family/care/HelpCareCard.vue'
import ElderReminderSection from '@/components/elder/service/ElderReminderSection.vue'
import ImportantDatesBlock from '@/components/elder/ImportantDatesBlock.vue'
import { confirmDialog } from '@/utils/feedback'
import { reminderDeleteText } from '@/utils/reminderHelpers'

const search = ref('')
const route = useRoute()
const vSection = {
  mounted: focusSection,
  updated(section, binding) {
    if (binding.value !== binding.oldValue) focusSection(section, binding)
  },
  unmounted() {
    search.value = ''
  }
}
function focusSection(section, { value }) {
  if (!['#help', '#medicine'].includes(value)) return
  requestAnimationFrame(() => {
    const target = section.querySelector(value)
    if (!target?.isConnected) return
    target.focus({ preventScroll: true })
    target.scrollIntoView({ block: 'start' })
  })
}
async function confirmReminderDelete({ item, userId, signal, confirm, cancel }, elder) {
  if (String(userId) !== String(elder.id)) {
    cancel()
    return
  }
  try {
    await confirmDialog(reminderDeleteText(elder.name || '这位家人', item), '删除用药提醒', {
      signal,
      confirmButtonText: '删除这条提醒'
    })
  } catch {
    cancel()
    return
  }
  if (!signal.aborted) await confirm()
}
</script>
<style scoped>
.care-content {
  display: grid;
  gap: clamp(16px, 2vw, 24px);
  grid-template-columns: minmax(0, 1fr);
}
.care-workspace {
  display: grid;
  grid-template-columns: minmax(0, 1.6fr) minmax(310px, 1fr);
  gap: clamp(16px, 2vw, 24px);
  align-items: stretch;
}
.care-workspace :deep(.important-dates-header) {
  font-size: 20px;
  color: var(--ds-text);
}
.care-workspace :deep(.important-dates-header .el-icon) {
  color: var(--ds-accent);
}
.care-workspace :deep(.important-dates-card .el-card__header) {
  padding: 20px 22px 12px;
  border: 0;
}
.care-workspace :deep(.important-dates-card .el-card__body) {
  padding-block: 8px 18px;
}
.care-workspace :deep(.important-dates-empty-copy p) {
  color: var(--ds-muted);
  font-size: 16px;
}
.care-workspace :deep(.important-dates-card) {
  border-radius: 20px;
  min-width: 0;
  border: 1px solid var(--ds-line);
  box-shadow: 0 5px 20px rgb(31 69 49 / 4%);
}
.care-content [tabindex='-1']:focus {
  outline: 2px solid var(--ds-accent);
  outline-offset: 3px;
}
@media (max-width: 960px) {
  .care-workspace {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
