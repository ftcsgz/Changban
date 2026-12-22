export const categories = {
  help: '站内求助',
  message: '家庭留言',
  reminder: '用药提醒',
  checkin: '报平安',
  binding: '家庭绑定',
  weekly: '家庭周报',
  security: '账号安全'
}

const labels = {
  help: {
    created: '收到站内求助，请查看最新进度',
    claimed: '家人已接手求助',
    contacted: '家人已确认取得联系',
    released: '求助正在等待其他家人接手',
    done: '家人已处理完成'
  },
  message: { created: '收到一条新的家庭留言' },
  reminder: {
    created: '家人新增了用药提醒',
    updated: '家人修改了用药提醒',
    deleted: '家人删除了用药提醒',
    taken: '家人确认了一条服药记录'
  },
  checkin: { created: '已报平安' },
  binding: {
    requested: '收到一条家庭绑定申请',
    withdrawn: '对方已撤回绑定申请',
    accepted: '家庭绑定申请已通过',
    rejected: '家庭绑定申请未通过',
    unbound: '一段家庭绑定已解除'
  }
}

export function inboxLabel(item) {
  if (item.category === 'security') return item.summary || '账号安全设置已更新'
  if (item.category === 'weekly') return item.weekStart + ' 起的周报已生成'
  return labels[item.category]?.[item.action] || '有一条新的家庭动态'
}

export function inboxTarget(item, elder) {
  const root = elder ? '/elder' : '/family'
  const care = elder ? '/service' : '/care'
  const section = {
    checkin: '/home',
    message: '/home#messages',
    help: care + (elder ? '#progress' : '#help'),
    reminder: care + '#medicine',
    binding: '/profile' + (item.action === 'requested' ? '#incoming' : '#family'),
    weekly: '/health?weekStart=' + encodeURIComponent(item.weekStart) + '#weekly',
    security: '/security'
  }[item.category]
  return root + (section || '/home')
}

export function inboxAction(item) {
  if (item.category === 'binding') return item.action === 'requested' ? '查看申请' : '查看家庭成员'
  return (
    {
      help: '查看进度',
      message: '查看留言',
      reminder: '查看用药提醒',
      checkin: '查看近况',
      weekly: '查看周报',
      security: '查看账号安全'
    }[item.category] || '查看详情'
  )
}
