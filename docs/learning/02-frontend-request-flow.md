# 前端请求与实时更新

常伴的普通查询和提交通过 Axios 完成。家庭动态另外使用一条持续打开的 SSE 连接。先追踪普通请求，再看哪一步触发另一端重新读取数据。

## 通用结构

```text
Vue Router
  → View
  → Component / Composable
  → api/*.js
  → api/request.js
  → HTTP /api/...
```

页面也可以直接调用 API 模块。双端共用的 `WeeklyReport.vue` 调用 [getWeeklyReport](../../frontend/src/api/health.js)，在切换周或卸载时通过 `AbortController` 取消旧查询。

## 示例一：健康趋势与新增健康记录

### 进入页面

`frontend/src/router/index.js` 将 `/elder/health` 配置为：

```text
ElderAppLayout.vue
  → views/elder/ElderHealth.vue
```

`ElderHealth.vue` 将健康主区域交给 `components/elder/health/ElderHealthSection.vue`。

### 查询趋势

```text
ElderHealth.vue
  → ElderHealthSection.vue
  → useHealthTrend.js
  → api/health.js:getHealthRecords
  → api/request.js
  → GET /api/health/records/{userId}
```

`ElderHealthSection.vue` 维护当前健康类型、周/月范围或自选日期。`useHealthTrend.js` 调用 `utils/healthRecords.js` 的 `buildHealthRecordsQuery`，形成如下查询参数之一：

```text
type=BP&range=week
type=GLUCOSE&range=month
type=HEART_RATE&startDate=YYYY-MM-DD&endDate=YYYY-MM-DD
```

返回的记录存入 composable 的 `healthRecords`，再作为 props 传给 `HealthTrendChart.vue`。图表只负责用 Chart.js 渲染，不负责发请求。

### 新增记录

```text
ElderHealthSection.vue
  → useHealthRecords.js:submitHealthRecord
  → api/health.js:createHealthRecord
  → POST /api/health/records
```

`useHealthRecords.js` 会根据类型组装请求体：血压使用 `systolic`、`diastolic`；血糖和心率使用 `value` 与单位。提交成功后页面刷新趋势数据。

## 示例二：家庭绑定

长辈和子女都可以发起申请。两个入口共用 `components/family/BindingDialog.vue` 输入对方注册手机号，后端根据登录身份校验申请方向。

### 长辈端发起和处理

```text
/elder/profile
  → views/elder/ElderProfile.vue
  → components/elder/profile/ElderFamilySection.vue
  → api/family.js 或 api/relationships.js
  → api/request.js
```

未绑定时，`/elder/home` 的首屏也提供「绑定家人」按钮。它和 `ElderFamilySection.vue` 都可以通过绑定对话框发送申请。长辈端涉及以下接口。

- `GET /api/family/my-family`
- `POST /api/family/bind/request-by-elder`
- `GET /api/family/bind/outgoing`
- `DELETE /api/family/bind/request/{requestId}`
- `GET /api/family/bind/pending-for-elder`
- `POST /api/family/bind/handle/{requestId}`
- `DELETE /api/family/bind/member/{memberId}`

### 子女端发起和处理

```text
/family/profile
  → views/family/FamilyProfile.vue
  ├─ components/family/BindingDialog.vue → api/family.js:requestBindByFamily
  ├─ api/family.js:getPendingBindForFamily
  ├─ api/family.js:handleBindRequest
  ├─ api/relationships.js:getOutgoingRequests / withdrawBindRequest / unbindMember
  └─ composables/useFamilyCare.js:loadElders
```

`FamilyProfile.vue` 分别管理收到的申请与已发出的申请。`useFamilyCare({ withInsight: false })` 只加载家庭成员，首页和健康页还会读取所选长辈的摘要。切换父母时会清空旧摘要，失效请求的结果会被忽略。

## `request.js` 做了什么

`frontend/src/api/request.js` 创建唯一 Axios 实例：

- 基础地址来自 `VITE_API_BASE_URL`，未设置时为 `/api`。
- 请求拦截器从 `localStorage` 读取 `authToken`，为登录、注册以外的请求设置 `Authorization: Bearer <token>`。
- 非静默请求会接入全局加载状态。
- 响应拦截器返回 `response.data`，并统一处理网络、超时、401、403、404 和服务器错误。
- 非登录、注册请求遇到 401 时会先核对请求使用的凭据。只有它仍属于当前会话，才清理登录状态并跳回登录页。

因此，`api/health.js` 中的 `request.get('/health/records/...')` 最终会请求 `/api/health/records/...`，无需页面拼接服务器主机名。

## 公开页如何判断邮箱功能是否可用

[recovery.js](../../frontend/src/api/recovery.js) 的 `recoveryOptions` 使用独立的 `fetch` 读取 `GET /api/public/recovery-options`，不附带已有会话凭据。页面根据 `mailAvailable` 决定是否展示邮箱验证入口。未启用邮件时仍可注册，找回账号时可以使用提前保存的备用恢复码。

## 一条留言如何更新到另一端

1. 登录后的 [PortalLayout](../../frontend/src/layouts/PortalLayout.vue) 调用 [provideFamilyEvents](../../frontend/src/composables/useFamilyEvents.js)，每个标签页维护一条连接。组件通过 `useFamilyEvents` 订阅感兴趣的事件，卸载后移除订阅。
2. [familyStream.js](../../frontend/src/utils/familyStream.js) 用带 Bearer 凭据的 `fetch` 读取 `GET /api/family/events`。收到 `ready` 表示连接可用，家庭事件提供重新查询的线索。
3. 家人发来留言时，留言板重新获取当前会话内容，[消息入口](../../frontend/src/components/family/InboxLink.vue)重新核对未读数。详情来自普通查询，消息列表由服务端保留。
4. 连接恢复后，`sync` 触发订阅组件重新查询。设备跨日时也会发出本地同步信号，刷新依赖今天日期的内容。页面恢复时不会自动重发写操作。

试着在两个独立浏览器配置中登录，先打开 Network 面板的 `events`，再发送一条留言。比较发送端的 POST、接收端的事件和接收端随后发出的 GET。可以对照[实时同步场景](../../frontend/e2e/realtime.mjs)阅读。

## 读代码时的检查问题

1. 这个页面是从哪条路由进入的？
2. 请求是在页面、组件还是 composable 发起的？原因是否合理？
3. API 函数定义在哪个 `api/*.js` 文件？
4. URL 是否仍然通过 `request.js` 统一发送？
5. 请求成功后更新的是哪个 `ref` 或 `computed` 所依赖的数据？
6. 失败时是页面自行提示，还是由 `request.js` 的统一错误处理提示？
