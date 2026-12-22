<template>
  <div class="site-container site-detail help-page">
    <header class="site-heading">
      <p class="site-kicker">帮助中心</p>
      <h1>使用常伴时的常见问题</h1>
      <p>选择一个主题，展开问题查看操作方法。</p>
    </header>
    <div class="help-content">
      <div class="help-topics" role="group" aria-label="帮助主题">
        <button
          v-for="(section, index) in sections"
          :key="section.title"
          type="button"
          :aria-pressed="topic === index"
          @click="topic = index"
        >
          {{ section.title }}
        </button>
      </div>
      <section :key="topic" aria-labelledby="faq-title" class="help-answers">
        <h2 id="faq-title">{{ sections[topic].title }}</h2>
        <details
          v-for="(item, index) in sections[topic].items"
          :key="item.question"
          :open="index === 0"
        >
          <summary>
            {{ item.question }}
            <i-ep-ArrowDown aria-hidden="true" />
          </summary>
          <p>{{ item.answer }}</p>
        </details>
        <RouterLink v-if="topic === 1" to="/about" class="site-link">查看家庭绑定步骤</RouterLink>
        <RouterLink v-else-if="topic === 0 && portal" :to="portal + '/security'" class="site-link">
          设置账号找回方式
        </RouterLink>
      </section>
    </div>
    <aside class="site-note">
      <i-ep-Warning aria-hidden="true" />
      <p>站内求助不会发短信或打电话。紧急情况请直接联系身边的人或当地紧急服务。</p>
    </aside>
    <RouterLink v-if="portal" :to="portal + '/home'" class="site-link return-home">
      返回我的首页
    </RouterLink>
  </div>
</template>
<script setup>
import { ref } from 'vue'

const topic = ref(0)
const portal =
  localStorage.getItem('authToken') &&
  (localStorage.getItem('userRole') === 'ROLE_FAMILY' ? '/family' : '/elder')
const sections = [
  {
    title: '账号与登录',
    items: [
      {
        question: '父母和子女要分别注册吗？',
        answer:
          '需要。注册时选择自己的身份，使用不同的用户名和手机号。登录时直接输入用户名和密码，常伴会自动打开对应页面。'
      },
      {
        question: '为什么登录不了？',
        answer:
          '请确认输入的是注册时设置的用户名，留意密码中的大小写和空格。如果提示无法连接，请检查网络后再试。'
      },
      {
        question: '忘记密码怎么办？',
        answer:
          '在登录页点“忘记密码”，按提示用已验证的邮箱或保存的备用恢复码验证身份。备用码只能用一次，请留在当前页面，5 分钟内设置新密码。未提前设置找回方式时，可查看自己浏览器里保存的密码。'
      },
      {
        question: '在哪里保存备用恢复码？',
        answer:
          '登录后，点右上角头像，进入“账号安全”。点“生成备用码”，输入当前密码并确认。请把备用码单独保存好，不要发给其他人。'
      },
      {
        question: '如何退出账号？',
        answer: '点击右上角的头像，选择“退出登录”。在共用设备上使用时，请不要勾选“记住用户名”。'
      }
    ]
  },
  {
    title: '家庭绑定',
    items: [
      {
        question: '父母和子女如何绑定？',
        answer:
          '双方都能发起申请。打开“我的”，父母点“绑定家人”，子女点“绑定父母”，输入对方注册时的手机号。对方在“我的”核对后同意即可。父母还没绑定家人时，也能直接从首页发起。'
      },
      {
        question: '绑错人了，如何撤回或解绑？',
        answer:
          '对方确认前，发起人可以在“我的”撤回申请，收到邀请的人也可以拒绝。绑定后，双方都可以在“我的”选择对应家人解除绑定。'
      },
      {
        question: '为什么看不到父母的记录？',
        answer:
          '请先确认绑定已生效，再核对当前选中的家人。所选日期没有记录，或双方已解除绑定时，也看不到对应数据。'
      }
    ]
  },
  {
    title: '日常使用',
    items: [
      {
        question: '怎么看今天的用药安排？',
        answer:
          '父母打开“日常安排”查看用药提醒，服药后再标记。子女可以在“家庭关怀”里选择家人，查看或管理提醒。提醒需要打开常伴查看，关闭网页后不会收到手机通知。'
      },
      {
        question: '怎样查看健康变化？',
        answer:
          '父母在“健康记录”中填写测量结果。子女在“父母健康”中选择家人和指标，再查看相应趋势。记录较少时，可能还看不出变化。'
      },
      {
        question: '家人能马上看到求助吗？',
        answer:
          '子女已登录且实时连接正常时，常伴会自动显示求助提示。网络不稳定或页面关闭时，家人可能无法及时看到。紧急时请直接打电话。'
      },
      {
        question: '怎样知道两端已同步？',
        answer:
          '登录后，顶部的绿点表示实时连接正常。报平安、求助、留言和用药提醒会自动更新。连接中断时，页面会提示并自动重连，恢复后会重新读取记录。'
      },
      {
        question: '怎么记下重要日期？',
        answer: '父母打开“日常安排”，在“日程与纪念日”中管理重要日期。子女可以在“家庭关怀”中查看。'
      },
      {
        question: '为什么父母首页看不到家庭留言板？',
        answer:
          '请先确认已绑定家人。开启简化首页时，点“家庭留言板”即可展开。与同一位父母绑定的其他子女也可以看到留言。'
      }
    ]
  }
]
</script>
<style scoped>
.help-page {
  max-width: 960px;
}
.return-home {
  margin-top: 16px;
}
.help-content {
  display: grid;
  grid-template-columns: 200px minmax(0, 1fr);
  gap: clamp(32px, 5vw, 66px);
  margin-bottom: 44px;
  align-items: start;
}
.help-topics {
  display: grid;
  gap: 8px;
}
.help-topics button {
  cursor: pointer;
  color: var(--site-text-muted);
  font-weight: 600;
  text-align: left;
  background: none;
  border: 1px solid transparent;
  min-height: 52px;
  padding: 8px 18px;
  border-radius: 14px;
}
.help-topics button:hover,
.help-topics [aria-pressed='true'] {
  color: var(--site-brand-hover);
  background: var(--site-brand-soft);
  border-color: #c4ded0;
}
.help-answers h2 {
  font-size: 23px;
  margin: 8px 0 18px;
}
.help-answers details {
  border-top: 1px solid var(--site-border);
}
.help-answers details:last-of-type {
  border-bottom: 1px solid var(--site-border);
}
.help-answers summary {
  display: flex;
  gap: 14px;
  justify-content: space-between;
  align-items: center;
  cursor: pointer;
  list-style: none;
  font-size: 18px;
  font-weight: 600;
  padding: 18px 2px;
}
.help-answers summary::-webkit-details-marker {
  display: none;
}
.help-answers summary:hover,
.help-answers details[open] summary {
  color: var(--site-brand);
}
.help-answers svg {
  width: 20px;
  height: 20px;
  flex-shrink: 0;
  color: var(--site-brand);
}
.help-answers details[open] svg {
  transform: rotate(180deg);
}
.help-answers p {
  color: var(--site-text-muted);
  line-height: 1.9;
  padding: 0 20px 20px 2px;
}
.help-answers .site-link {
  margin-top: 16px;
}
@media (max-width: 720px) {
  .help-content {
    grid-template-columns: 1fr;
    gap: 24px;
    margin-bottom: 24px;
  }
  .help-topics {
    grid-template-columns: repeat(3, 1fr);
    gap: 4px;
  }
  .help-topics button {
    padding: 6px 2px;
    text-align: center;
    min-height: 46px;
    font-size: 16px;
  }
  .help-answers summary {
    font-size: 17px;
  }
}
</style>
