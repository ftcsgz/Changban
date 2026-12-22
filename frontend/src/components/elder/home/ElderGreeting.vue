<template>
  <header class="greeting">
    <div>
      <p>
        {{ date }}
        <span v-if="weather?.ok && weather.temperature != null">
          ·
          {{ weather.latitude === 39.9042 && weather.longitude === 116.4074 ? '北京' : '预设地区' }}
          {{ weather.temperature }}℃ {{ weather.description }}
        </span>
      </p>
      <h1>{{ hello }}，{{ name }}</h1>
    </div>
    <svg viewBox="0 0 435 150" aria-hidden="true" preserveAspectRatio="xMaxYMax meet">
      <circle cx="306" cy="65" r="40" fill="#f9cd82" />
      <g fill="none" stroke="#608674" stroke-linecap="round" stroke-width="2">
        <path d="M186 48q8 -2 12 5 6 -9 14 -8M220 30q6 0 9 4 4 -6 10 -6" />
      </g>
      <path d="M0 150Q100 48 213 106T435 52V150" fill="#d0e4cf" />
      <path d="M20 150Q70 104 176 117T310 110Q412 59 435 83V150" fill="#a4c9af" />
      <path d="M88 150Q177 83 303 124L435 150" fill="#74ab8d" />
      <path d="M209 121V89l39-28 39 28v35" fill="#fff6de" />
      <path d="M203 92l45-33h46l43 33h-51l-38-26-38 26" fill="#b25c39" />
      <path d="M286 92h45v33h-45" fill="#edcea7" />
      <path d="M240 121v-19a8 8 0 0 1 16 0v19M224 95h8v10h-8m75 -9h14v12h-14" fill="#326753" />
      <g fill="#407d60">
        <ellipse cx="361" cy="94" rx="24" ry="40" />
        <ellipse cx="393" cy="85" rx="20" ry="54" />
        <ellipse cx="179" cy="106" rx="13" ry="26" />
      </g>
      <path
        d="M179 127V96m182 33V83l-11 12m43 28V61l10 15"
        fill="none"
        stroke="#234f3f"
        stroke-width="3"
      />
      <path d="M117 150Q233 100 342 122Q390 124 435 103V150Z" fill="#518e6e" />
      <path d="M248 116Q299 119 279 130T368 150H313Q241 144 260 132T245 117" fill="#fbdfaa" />
    </svg>
  </header>
</template>
<script setup>
import { computed } from 'vue'
const { now } = defineProps({
  weather: { type: Object, default: null },
  now: { type: Date, required: true }
})
const name = localStorage.getItem('userName') || '您好'
const date = computed(() =>
  now.toLocaleDateString('zh-CN', { month: 'long', day: 'numeric', weekday: 'long' })
)
const hello = computed(() =>
  now.getHours() < 11
    ? '早上好'
    : now.getHours() < 14
      ? '中午好'
      : now.getHours() < 18
        ? '下午好'
        : '晚上好'
)
</script>
<style scoped>
.greeting {
  display: flex;
  position: relative;
  align-items: center;
  min-height: 155px;
  border-radius: 24px;
  overflow: hidden;
  background: linear-gradient(105deg, #e3f1e6 20%, #f9f3db 90%);
  padding: 24px 34px;
}
.greeting div {
  position: relative;
  z-index: 1;
  max-width: 65%;
  overflow-wrap: anywhere;
}
.greeting p {
  font-size: 17px;
  font-weight: 600;
  color: #406957;
}
.greeting h1 {
  font-size: clamp(27px, 3vw, 36px);
  margin-top: 5px;
  font-weight: 750;
  letter-spacing: 0.02em;
}
svg {
  position: absolute;
  right: 0;
  bottom: 0;
  height: 100%;
  max-width: 48%;
}
@media (max-width: 680px) {
  .greeting {
    border-radius: 18px;
    min-height: 120px;
    padding: 16px 18px 40px;
  }
  .greeting div {
    width: 100%;
    max-width: 100%;
  }
  .greeting p {
    font-size: 16px;
  }
  .greeting h1 {
    font-size: 24px;
    max-width: 92%;
    text-wrap: balance;
  }
  svg {
    max-width: 51%;
    height: auto;
  }
}
</style>
