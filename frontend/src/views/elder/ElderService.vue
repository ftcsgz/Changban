<template>
  <div class="elder-page service">
    <h1>日常安排</h1>
    <nav class="switcher" aria-label="日常安排分类">
      <router-link
        v-for="item in tabs"
        :key="item.hash"
        :to="'/elder/service#' + item.hash"
        :aria-current="active === item.hash ? 'page' : null"
      >
        {{ item.label }}
      </router-link>
    </nav>
    <section v-if="active === 'medicine'" id="medicine" class="surface">
      <ElderReminderSection
        v-model:search-query="search"
        :user-id="userId"
        :elder-name="name"
        :task="task"
        elder-mode
        @reminder-delete-confirm-request="remove"
      />
    </section>
    <div v-else-if="active === 'schedule'" id="schedule" class="schedule">
      <ElderScheduleSection class="surface" :user-id="userId" :task="task" elder-mode />
      <ImportantDatesBlock :elder-id="userId" editable />
    </div>
    <section v-else id="safety" class="surface">
      <ElderSafetySection :user-id="userId" elder-mode />
    </section>
  </div>
</template>
<script setup>
import { ref, computed } from 'vue'
import { useRoute } from 'vue-router'
import { confirmDialog } from '@/utils/feedback'
import { reminderDeleteText } from '@/utils/reminderHelpers'
import ElderSafetySection from '@/components/elder/service/ElderSafetySection.vue'
import ElderReminderSection from '@/components/elder/service/ElderReminderSection.vue'
import ElderScheduleSection from '@/components/elder/service/ElderScheduleSection.vue'
import ImportantDatesBlock from '@/components/elder/ImportantDatesBlock.vue'
const userId = Number(localStorage.getItem('userId')),
  name = localStorage.getItem('userName') || '您',
  search = ref('')
const tabs = [
  { hash: 'medicine', label: '用药提醒' },
  { hash: 'schedule', label: '日程与纪念日' },
  { hash: 'safety', label: '安全联络' }
]
const route = useRoute()
const task = computed(() => (typeof route.query.task === 'string' ? route.query.task : ''))
const active = computed(() => {
  if (['#contacts', '#progress'].includes(route.hash)) return 'safety'
  return tabs.find((t) => '#' + t.hash === route.hash)?.hash || 'medicine'
})
async function remove({ item, confirm, cancel, signal }) {
  try {
    await confirmDialog(reminderDeleteText(name, item), '删除用药提醒', {
      signal,
      confirmButtonText: '删除这条提醒'
    })
  } catch {
    cancel()
    return
  }
  await confirm()
}
</script>
<style scoped>
.service,
.schedule {
  display: grid;
  gap: 20px;
  min-width: 0;
}
.switcher {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  padding: 5px;
  gap: 4px;
  background: #e4eee7;
  border-radius: 18px;
}
.switcher a {
  display: grid;
  place-items: center;
  min-height: 54px;
  font-weight: 650;
  text-align: center;
  color: #455f51;
  border-radius: 14px;
}
.switcher a[aria-current] {
  background: white;
  color: var(--ds-accent);
  box-shadow: 0 2px 7px #17493215;
}
.service :deep(li[data-task][aria-current='true']) {
  background: #eef8f1;
  border-radius: 12px;
  outline: 2px solid var(--ds-accent);
  outline-offset: 2px;
  padding-inline: 12px;
}
@media (max-width: 620px) {
  .service,
  .schedule {
    gap: 14px;
  }
  .switcher {
    font-size: 16px;
    grid-template-columns: 1fr 1.35fr 1fr;
  }
}
</style>
