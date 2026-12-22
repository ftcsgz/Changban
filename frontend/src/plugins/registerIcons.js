import {
  ArrowDown,
  Avatar,
  Bell,
  Calendar,
  ChatDotRound,
  CircleCheck,
  Clock,
  Connection,
  EditPen,
  FirstAidKit,
  Lock,
  Moon,
  Notebook,
  Odometer,
  Phone,
  Plus,
  Position,
  TrendCharts,
  Warning
} from '@element-plus/icons-vue'

/** 仅注册页面实际用到的图标，减小打包体积 */
const PAIRS = [
  ['i-ep-ArrowDown', ArrowDown],
  ['i-ep-Bell', Bell],
  ['i-ep-Calendar', Calendar],
  ['i-ep-ChatDotRound', ChatDotRound],
  ['i-ep-CircleCheck', CircleCheck],
  ['i-ep-Clock', Clock],
  ['i-ep-Connection', Connection],
  ['i-ep-EditPen', EditPen],
  ['i-ep-FirstAidKit', FirstAidKit],
  ['i-ep-Lock', Lock],
  ['i-ep-Moon', Moon],
  ['i-ep-Notebook', Notebook],
  ['i-ep-Odometer', Odometer],
  ['i-ep-Phone', Phone],
  ['i-ep-Plus', Plus],
  ['i-ep-Position', Position],
  ['i-ep-TrendCharts', TrendCharts],
  ['i-ep-Users', Avatar],
  ['i-ep-Warning', Warning]
]

export function registerIcons(app) {
  for (const [name, comp] of PAIRS) {
    app.component(name, comp)
  }
}
