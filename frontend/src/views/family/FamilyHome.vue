<template>
  <FamilyHeader v-slot="{ elder, insight, busy, error, refresh }" title="家庭近况">
    <div class="family-overview">
      <ParentStatusCard
        :insight="insight"
        :name="elder.name || '家人'"
        :phone="dialablePhone(elder.phone)"
        :busy="busy"
        :error="error"
        @refresh="refresh"
      />
      <FamilyQuickActions :elder="elder" />
    </div>
    <FamilyMessageBoard id="messages" :elder-id="elder.id" :elder-name="elder.name" />
  </FamilyHeader>
</template>
<script setup>
import FamilyHeader from '@/components/family/home/FamilyHeader.vue'
import ParentStatusCard from '@/components/family/home/ParentStatusCard.vue'
import FamilyQuickActions from '@/components/family/home/FamilyQuickActions.vue'
import FamilyMessageBoard from '@/components/family/FamilyMessageBoard.vue'
import { dialablePhone } from '@/components/family/presentation'
</script>
<style scoped>
.family-overview {
  display: grid;
  grid-template-columns: minmax(0, 1.85fr) minmax(312px, 1fr);
  gap: clamp(16px, 2vw, 24px);
}
@media (max-width: 950px) {
  .family-overview {
    grid-template-columns: minmax(0, 1fr);
  }
}
</style>
