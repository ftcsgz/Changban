<template>
  <div class="public-home">
    <section class="site-container home-hero" aria-labelledby="home-heading">
      <div class="home-hero__copy">
        <p class="site-kicker">家庭健康与关怀</p>
        <h1 id="home-heading">
          报声平安，
          <br />
          <span>让家人</span>
          <em>
            放心
            <svg aria-hidden="true" viewBox="0 0 130 14" preserveAspectRatio="none">
              <path
                d="M4 11Q64 -2 126 8"
                fill="none"
                stroke="currentColor"
                stroke-width="5"
                stroke-linecap="round"
              />
            </svg>
          </em>
        </h1>
        <p class="home-lead">
          爸妈记下日常健康变化，子女绑定后就能查看近况、设置用药提醒、给家里留言。
        </p>
        <template v-if="!homePath">
          <div class="home-hero__actions" role="group" aria-label="选择身份注册">
            <RouterLink to="/register?role=ROLE_ELDER" class="site-button">
              我是父母
              <i-ep-ArrowDown aria-hidden="true" />
            </RouterLink>
            <RouterLink to="/register?role=ROLE_FAMILY" class="site-button site-button--light">
              我是子女
              <i-ep-ArrowDown aria-hidden="true" />
            </RouterLink>
          </div>
          <p class="home-hero__login">
            选择身份注册，已有账号可
            <RouterLink class="site-link" to="/login">直接登录</RouterLink>
          </p>
        </template>
        <RouterLink v-else class="site-button" :to="homePath">进入我的首页</RouterLink>
      </div>
      <div class="home-hero__image">
        <img
          :src="heroImg"
          width="1587"
          height="898"
          alt="爸爸和女儿坐在窗边，一起看手机"
          fetchpriority="high"
          @error="heroImg = fallbackHero"
        />
      </div>
    </section>

    <section class="home-preview" aria-labelledby="preview-heading">
      <div class="site-container">
        <div class="preview-head">
          <h2 id="preview-heading">在常伴可以做什么？</h2>
          <div class="role-switch" role="group" aria-label="选择查看的功能">
            <button
              v-for="option in roles"
              :key="option.key"
              :aria-pressed="active === option.key"
              type="button"
              @click="active = option.key"
            >
              {{ option.label }}
            </button>
          </div>
        </div>
        <ul class="feature-list" aria-live="polite">
          <li v-for="feature in features[active]" :key="feature.title">
            <span class="feature-icon"><component :is="feature.icon" aria-hidden="true" /></span>
            <div>
              <h3>{{ feature.title }}</h3>
              <p>{{ feature.text }}</p>
            </div>
          </li>
        </ul>
      </div>
    </section>
    <section class="site-container home-connect" aria-labelledby="connect-heading">
      <div>
        <h2 id="connect-heading">第一次和家人一起用？</h2>
        <p>
          各自注册账号后，父母或子女都可以用对方的手机号发起绑定。对方同意后才会共享，双方都能解除绑定。
        </p>
        <RouterLink class="site-link" to="/about">
          查看绑定步骤
          <i-ep-ArrowDown aria-hidden="true" />
        </RouterLink>
      </div>
      <img
        :src="familyPhoto"
        width="860"
        height="1110"
        alt="母女坐在沙发上，一起使用手机和平板"
        loading="lazy"
        @error="familyPhoto = fallbackHero"
      />
    </section>
  </div>
</template>
<script setup>
import { ref } from 'vue'
import fallbackHero from '@/assets/landing/family-bind-guide.svg?url'

const heroImg = ref(import.meta.env.BASE_URL + 'images/home/hero-home.webp')
const familyPhoto = ref(import.meta.env.BASE_URL + 'images/register-hero.jpg')
const role = localStorage.getItem('userRole')
const homePath =
  localStorage.getItem('authToken') && (role === 'ROLE_FAMILY' ? '/family/home' : '/elder/home')
const roles = [
  { key: 'elder', label: '父母端' },
  { key: 'family', label: '子女端' }
]
const active = ref(role === 'ROLE_FAMILY' ? 'family' : 'elder')
const features = {
  elder: [
    { icon: 'i-ep-EditPen', title: '记下健康变化', text: '记录血压、血糖和心率。' },
    { icon: 'i-ep-Bell', title: '看今天的提醒', text: '查看用药和日程，服药后标记完成。' },
    {
      icon: 'i-ep-ChatDotRound',
      title: '给家里报平安',
      text: '报声平安，和家人聊聊今天。'
    }
  ],
  family: [
    {
      icon: 'i-ep-TrendCharts',
      title: '了解父母近况',
      text: '分别查看爸妈的健康趋势。'
    },
    {
      icon: 'i-ep-Calendar',
      title: '帮忙设提醒',
      text: '核对用药时间，帮爸妈设提醒。'
    },
    {
      icon: 'i-ep-ChatDotRound',
      title: '回应家人',
      text: '查看报平安、处理站内求助。'
    }
  ]
}
</script>
<style scoped>
.home-hero {
  display: grid;
  grid-template-columns: minmax(0, 0.84fr) minmax(0, 1.16fr);
  gap: clamp(35px, 5vw, 76px);
  align-items: center;
  padding-block: clamp(48px, 5vw, 78px);
}
.home-hero__copy {
  padding-block: 10px;
}
.home-hero h1 {
  font-size: clamp(46px, 5.15vw, 70px);
  line-height: 1.23;
  letter-spacing: 0.015em;
}
.home-hero h1 em {
  font-style: normal;
  position: relative;
  display: inline-block;
  color: var(--site-brand);
}
.home-hero h1 svg {
  position: absolute;
  width: 102%;
  height: 0.2em;
  left: 0;
  bottom: -0.06em;
  color: #eeb977;
}
.home-lead {
  text-wrap: balance;
  max-width: 24em;
  margin: 26px 0 30px;
  font-size: clamp(17px, 1.36vw, 19px);
  line-height: 1.85;
  color: var(--site-text-muted);
}
.home-hero__actions {
  display: flex;
  gap: 14px;
}
.home-hero__actions .site-button {
  min-height: 56px;
  padding-inline: 26px;
  gap: 20px;
}
.home-hero__actions svg,
.home-connect svg {
  width: 18px;
  height: 18px;
  transform: rotate(-90deg);
}
.home-hero__login {
  font-size: 16px;
  color: var(--site-text-muted);
  margin-top: 8px;
}
.home-hero__login .site-link {
  margin-left: 4px;
}
.home-hero__image {
  position: relative;
  isolation: isolate;
}
.home-hero__image::before {
  content: '';
  position: absolute;
  inset: 16% -12px -12px 25%;
  border-radius: 22px;
  background: #f6e7d1;
  z-index: -1;
}
.home-hero__image img {
  display: block;
  width: 100%;
  height: clamp(370px, 35vw, 462px);
  object-fit: cover;
  object-position: 75% center;
  border-radius: 22px;
  background: var(--site-apricot);
}
.home-preview {
  padding-block: clamp(38px, 4vw, 62px);
  background: #edf4ee;
}
.preview-head,
.home-connect {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
}
.role-switch {
  display: inline-flex;
  gap: 4px;
  background: #fff;
  border: 1px solid #d6e4d9;
  border-radius: 16px;
  padding: 4px;
}
.role-switch button {
  min-height: 44px;
  padding: 0 22px;
  font-size: 16px;
  font-weight: 700;
  color: var(--site-text-muted);
  cursor: pointer;
  border: 0;
  background: transparent;
  border-radius: 12px;
}
.role-switch button:hover {
  color: var(--site-brand);
  background: var(--site-brand-soft);
}
.role-switch [aria-pressed='true'],
.role-switch [aria-pressed='true']:hover {
  color: #fff;
  background: var(--site-brand);
}
.feature-list {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: clamp(26px, 4.4vw, 64px);
  margin-top: 34px;
  list-style: none;
}
.feature-list li {
  display: flex;
  align-items: flex-start;
  gap: 16px;
}
.feature-icon {
  display: grid;
  place-items: center;
  background: #fff;
  color: var(--site-brand);
  border-radius: 16px;
  width: 54px;
  height: 54px;
  flex-shrink: 0;
}
.feature-icon svg {
  width: 28px;
  height: 28px;
}
.feature-list p,
.home-connect p {
  text-wrap: balance;
  margin-top: 9px;
  color: var(--site-text-muted);
}
.home-connect {
  padding-block: clamp(50px, 6vw, 96px);
  gap: clamp(36px, 6vw, 90px);
}
.home-connect img {
  order: -1;
  width: 43%;
  height: clamp(245px, 22vw, 310px);
  border-radius: 20px;
  object-fit: cover;
  object-position: 50% 51%;
}
.home-connect p {
  max-width: 30em;
  font-size: 18px;
  line-height: 1.9;
  margin-block: 18px 10px;
}
@media (max-width: 1000px) {
  .home-hero {
    grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
    gap: 26px;
  }
  .home-hero__actions .site-button {
    padding-inline: 16px;
    gap: 12px;
  }
  .feature-list li {
    flex-direction: column;
  }
}
@media (max-width: 760px) {
  .home-hero {
    grid-template-columns: 1fr;
    gap: 20px;
    padding-block: 34px 44px;
  }
  .home-hero__copy {
    padding: 0;
  }
  .home-hero h1 {
    font-size: clamp(39px, 10.7vw, 52px);
  }
  .home-lead {
    margin: 20px 0 22px;
    max-width: 31em;
    line-height: 1.75;
  }
  .home-hero__actions {
    max-width: 400px;
    gap: 12px;
  }
  .home-hero__actions .site-button {
    flex: 1;
    padding-inline: 6px;
    min-height: 52px;
    gap: 8px;
  }
  .home-hero__login {
    margin-top: 4px;
  }
  .home-hero__image img {
    height: auto;
    aspect-ratio: 1.6;
    border-radius: 18px;
  }
  .home-hero__image::before {
    inset: 16% -7px -7px 25%;
    border-radius: 18px;
  }
  .preview-head,
  .home-connect {
    align-items: flex-start;
    flex-direction: column;
  }
  .feature-list {
    grid-template-columns: 1fr;
    gap: 24px;
    margin-top: 28px;
  }
  .feature-list li {
    flex-direction: row;
    gap: 14px;
  }
  .feature-list h3 {
    font-size: 19px;
  }
  .feature-list p {
    margin-top: 4px;
  }
  .feature-icon {
    width: 48px;
    height: 48px;
  }
  .feature-icon svg {
    width: 24px;
    height: 24px;
  }
  .home-connect {
    gap: 18px;
    padding-block: 38px;
  }
  .home-connect p {
    font-size: 17px;
    margin-block: 12px 6px;
  }
  .home-connect img {
    order: 0;
    width: 100%;
    height: auto;
    aspect-ratio: 1.55;
  }
}
@media (max-width: 360px) {
  .home-hero__actions .site-button {
    font-size: 16px;
  }
}
</style>
