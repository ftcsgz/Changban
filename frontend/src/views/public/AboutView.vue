<template>
  <article class="site-container site-detail about-page">
    <header class="site-heading">
      <p class="site-kicker">功能介绍</p>
      <h1>和家人建立连接</h1>
      <p>父母可以先独立记录自己的日常。想让子女一起看时，双方用各自的账号完成绑定。</p>
    </header>
    <ol class="steps">
      <li v-for="(step, index) in steps" :key="step.title">
        <span aria-hidden="true">{{ index + 1 }}</span>
        <div>
          <h2>{{ step.title }}</h2>
          <p>{{ step.detail }}</p>
        </div>
      </li>
    </ol>
    <section class="about-access" aria-labelledby="access-title">
      <h2 id="access-title">绑定后，家人可以做什么？</h2>
      <div class="about-roles">
        <article>
          <h3>
            <i-ep-Notebook aria-hidden="true" />
            父母端
          </h3>
          <ul>
            <li>记录血压、血糖和心率。</li>
            <li>查看用药提醒，管理日程和重要日期。</li>
            <li>报平安、写留言或发起站内求助。</li>
          </ul>
        </article>
        <article>
          <h3>
            <i-ep-TrendCharts aria-hidden="true" />
            子女端
          </h3>
          <ul>
            <li>选择家人，查看近况和健康趋势。</li>
            <li>帮父母管理用药提醒，查看服药标记。</li>
            <li>查看报平安、留言，处理站内求助。</li>
          </ul>
        </article>
      </div>
      <p class="about-privacy">
        <i-ep-Lock aria-hidden="true" />
        双方都可以在“我的”中解除绑定。解除后，子女将无法通过这段关系继续查看父母的记录。
      </p>
    </section>
    <aside class="site-note">
      <i-ep-Warning aria-hidden="true" />
      <p>
        求助只在常伴站内显示，不会发送短信或自动拨打电话。遇到紧急情况，请直接联系身边的人或当地紧急服务。
      </p>
    </aside>
    <div class="about-actions">
      <RouterLink v-if="!signedIn" to="/register" class="site-button">注册账号</RouterLink>
      <RouterLink v-else :to="profile" class="site-button">管理家庭关系</RouterLink>
      <RouterLink class="site-link" to="/help">查看常见问题</RouterLink>
    </div>
  </article>
</template>
<script setup>
const signedIn = Boolean(localStorage.getItem('authToken'))
const profile =
  localStorage.getItem('userRole') === 'ROLE_FAMILY' ? '/family/profile' : '/elder/profile'
const steps = [
  {
    title: '分别注册账号',
    detail: '父母选“我是父母”，子女选“我是子女”。每人使用自己的用户名和手机号。'
  },
  {
    title: '一方发起绑定',
    detail: '打开“我的”，父母点“绑定家人”，子女点“绑定父母”。输入对方注册时的手机号并发送申请。'
  },
  {
    title: '另一方确认申请',
    detail: '收到邀请后，在“我的”中核对姓名和手机号。确认是自己的家人再同意，陌生申请可以直接拒绝。'
  }
]
</script>
<style scoped>
.about-page {
  max-width: 1040px;
}
.steps {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: clamp(26px, 4vw, 60px);
  padding: clamp(22px, 3vw, 42px);
  border-radius: 22px;
  list-style: none;
  background: var(--site-brand-soft);
}
.steps span {
  display: grid;
  place-items: center;
  background: var(--site-brand);
  color: white;
  font-size: 18px;
  font-weight: 700;
  width: 40px;
  height: 40px;
  border-radius: 50%;
  margin-bottom: 18px;
}
.steps h2 {
  font-size: 21px;
}
.steps p {
  color: var(--site-text-muted);
  margin-top: 8px;
}
.about-access {
  margin-block: clamp(38px, 5vw, 66px) 28px;
}
.about-roles {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 30px;
  margin-top: 26px;
}
.about-roles article {
  padding: 24px;
  border: 1px solid var(--site-border);
  border-radius: 18px;
  background: #fff;
}
.about-roles h3,
.about-privacy,
.about-actions {
  display: flex;
  align-items: center;
  gap: 12px;
}
.about-roles h3 {
  color: var(--site-brand);
}
.about-roles svg,
.about-privacy svg {
  width: 24px;
  height: 24px;
  flex-shrink: 0;
}
.about-roles ul {
  list-style: disc;
  padding-left: 1.3em;
  margin-top: 14px;
  color: var(--site-text-muted);
}
.about-roles li + li {
  margin-top: 8px;
}
.about-roles li::marker {
  color: var(--site-brand);
}
.about-privacy {
  margin-top: 24px;
  align-items: flex-start;
}
.about-privacy svg {
  margin-top: 3px;
  color: var(--site-brand);
}
.about-actions {
  gap: 24px;
  flex-wrap: wrap;
  margin-top: 28px;
}
@media (max-width: 790px) {
  .steps,
  .about-roles {
    grid-template-columns: 1fr;
    gap: 22px;
  }
  .steps li {
    display: flex;
    gap: 14px;
  }
  .steps span {
    flex-shrink: 0;
    width: 32px;
    height: 32px;
    font-size: 16px;
  }
  .steps h2 {
    font-size: 20px;
  }
  .about-roles article {
    padding: 20px;
  }
}
</style>
