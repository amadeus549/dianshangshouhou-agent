<script setup>
import { computed, nextTick, onMounted, onUnmounted, ref, watch } from 'vue'
import {
  LayoutDashboard,
  Tickets,
  BookOpen,
  History,
  ChevronRight,
  ChevronLeft,
  Menu,
  PanelLeft,
  Plus,
  ArrowUpRight,
  ArrowRight,
  Inbox,
  ScanLine,
  ClipboardCheck,
  CircleCheck,
  CalendarDays,
  Search,
  ChartPie,
  X,
  AudioLines,
  Check,
  LoaderCircle,
  RefreshCw,
  Layers3,
  Headphones,
} from 'lucide-vue-next'
import { ElButton, ElSkeleton, ElSkeletonItem } from 'element-plus'
import { m, useReducedMotion } from 'motion-v'
import LoginView from './LoginView.vue'
import { api, getSession, saveSession, states, stamp, ticketNo, dayKey } from './data'
import WaveArt from './WaveArt.vue'
import TrendChart from './TrendChart.vue'
import TicketDetail from './TicketDetail.vue'

const session = ref(getSession())
const reducedMotion = useReducedMotion()
const writable = computed(() => ['ADMIN', 'OPERATOR'].includes(session.value?.role))
const indexing = ref(false)
function signOut() {
  saveSession(null)
  session.value = null
  detailSeq++
  detail.value = null
  creating.value = false
  activePolicy.value = null
}
function signedIn(value) {
  session.value = value
  load()
}
async function reindex() {
  indexing.value = true
  try {
    const result = await api('policies/index', {})
    flash('Milvus 已入库 ' + result.count + ' 条政策')
  } catch (e) {
    flash(e.message, true)
  } finally {
    indexing.value = false
  }
}
const nav = [
  { key: 'overview', name: '工作台概览', icon: LayoutDashboard },
  { key: 'tickets', name: '工单中心', icon: Tickets },
  { key: 'policies', name: '政策知识库', icon: BookOpen },
  { key: 'events', name: '运行日志', icon: History },
]
const page = ref('overview'),
  mobile = ref(false),
  tickets = ref([]),
  events = ref([]),
  policies = ref([]),
  orders = ref([]),
  model = ref(''),
  loading = ref(true),
  failure = ref('')
const busy = ref(false),
  detail = ref(null),
  creating = ref(false),
  toast = ref(''),
  isError = ref(false)
const query = ref(''),
  filter = ref('ALL'),
  priority = ref('ALL'),
  pageIndex = ref(1),
  knowledgeQuery = ref(''),
  searchResults = ref(null),
  activePolicy = ref(null),
  logType = ref('全部')
const emptyForm = () => ({
  orderId: '',
  title: '',
  detail: '',
  priority: 'NORMAL',
})
const form = ref(emptyForm()),
  formError = ref(''),
  newTitle = ref(null)
const name = computed(() => nav.find((n) => n.key === page.value)?.name)
const today = dayKey(new Date()),
  dateLabel = new Intl.DateTimeFormat('zh-CN', {
    year: 'numeric',
    month: 'long',
    day: 'numeric',
    weekday: 'long',
  }).format(new Date())
const count = (key) => tickets.value.filter((t) => t.status === key).length
const closed = computed(() => count('DONE') + count('REJECTED'))
const metrics = computed(() => [
  {
    title: '工单总量',
    value: tickets.value.length,
    icon: Tickets,
    tone: 'green',
    foot: '累计受理工单',
    filter: 'ALL',
  },
  {
    title: '待 Agent 分析',
    value: count('NEW'),
    icon: ScanLine,
    tone: 'blue',
    foot: '等待生成处理建议',
    filter: 'NEW',
  },
  {
    title: '待人工审核',
    value: count('REVIEW'),
    icon: ClipboardCheck,
    tone: 'amber',
    foot: '等待客服确认方案',
    filter: 'REVIEW',
  },
  {
    title: '已办结工单',
    value: closed.value,
    icon: CircleCheck,
    tone: 'violet',
    foot: '已完成审核流程',
    filter: 'CLOSED',
  },
])
const distribution = computed(() =>
  Object.entries(states)
    .map(([key, v]) => ({ ...v, key, n: count(key) }))
    .filter((s) => s.n || s.key !== 'REJECTED'),
)
const donut = computed(() => {
  let start = 0
  const parts = []
  for (const s of distribution.value) {
    if (!s.n) continue
    const end = start + (360 * s.n) / tickets.value.length
    parts.push(
      s.color + ' ' + start + 'deg ' + Math.max(start, end - 2) + 'deg',
      '#fff ' + Math.max(start, end - 2) + 'deg ' + end + 'deg',
    )
    start = end
  }
  return parts.length ? 'conic-gradient(' + parts.join(',') + ')' : '#edf1ed'
})
const filtered = computed(() =>
  tickets.value.filter((t) => {
    const match =
      filter.value === 'ALL' ||
      filter.value === t.status ||
      (filter.value === 'CLOSED' && ['DONE', 'REJECTED'].includes(t.status))
    return (
      match &&
      (priority.value === 'ALL' || t.priority === priority.value) &&
      [t.title, t.customer, t.orderId, ticketNo(t.id), t.category]
        .join(' ')
        .toLowerCase()
        .includes(query.value.trim().toLowerCase())
    )
  }),
)
const totalPages = computed(() =>
  Math.max(1, Math.ceil(filtered.value.length / 8)),
)
const rows = computed(() =>
  page.value === 'overview'
    ? tickets.value.slice(0, 5)
    : filtered.value.slice((pageIndex.value - 1) * 8, pageIndex.value * 8),
)
const visibleEvents = computed(() =>
  events.value.filter(
    (e) => logType.value === '全部' || e.actor === logType.value,
  ),
)
let timer,
  searchSeq = 0,
  detailSeq = 0,
  focusBeforeDialog
function flash(message, error = false) {
  clearTimeout(timer)
  toast.value = message
  isError.value = error
  timer = setTimeout(() => (toast.value = ''), 4500)
}
async function refresh() {
  const state = await api('workspace')
  tickets.value = state.tickets
  events.value = state.events
  model.value = state.model
}
async function load() {
  loading.value = true
  failure.value = ''
  try {
    const [p, o] = await Promise.all([
      api('policies'),
      api('orders'),
      refresh(),
    ])
    policies.value = p
    orders.value = o
  } catch (e) {
    failure.value = e.message
  } finally {
    loading.value = false
  }
}
function route() {
  let key = location.hash.slice(1)
  page.value = nav.some((n) => n.key === key) ? key : 'overview'
  mobile.value = false
  detail.value = null
  creating.value = false
  activePolicy.value = null
  window.scrollTo(0, 0)
}
function go(key, status = 'ALL') {
  if (key === 'tickets') {
    filter.value = status
    query.value = ''
    priority.value = 'ALL'
    pageIndex.value = 1
  }
  location.hash = key
  route()
}
function openPolicy(policy, trigger) {
  focusBeforeDialog = trigger
  activePolicy.value = policy
}
async function openTicket(id) {
  const request = ++detailSeq
  try {
    const d = await api('tickets/' + id)
    if (request === detailSeq) {
      focusBeforeDialog = document.activeElement
      detail.value = d
    }
  } catch (e) {
    flash(e.message, true)
  }
}
function openCreate() {
  focusBeforeDialog = document.activeElement
  form.value = emptyForm()
  formError.value = ''
  creating.value = true
  nextTick(() => newTitle.value?.focus())
}
function closeModal() {
  if (busy.value) return
  detailSeq++
  detail.value = null
  creating.value = false
  activePolicy.value = null
  nextTick(() => focusBeforeDialog?.focus())
}
async function create() {
  if (busy.value) return
  busy.value = true
  formError.value = ''
  try {
    detail.value = await api('tickets', form.value)
    creating.value = false
    await refresh()
    flash('工单已创建')
  } catch (e) {
    formError.value = e.message
    flash(e.message, true)
  } finally {
    busy.value = false
  }
}
async function act(action, note) {
  if (busy.value || !detail.value) return
  busy.value = true
  const id = detail.value.ticket.id
  try {
    detail.value = await api('tickets/' + id + '/' + action, {
      version: detail.value.ticket.version,
      note,
    })
    await refresh()
    flash(
      action === 'analyze' ? 'Agent 分析完成，等待人工审核' : '处理结果已保存',
    )
  } catch (e) {
    flash(e.message, true)
    if (e.status === 409) {
      detail.value = await api('tickets/' + id)
      await refresh()
    }
  } finally {
    busy.value = false
  }
}
watch([filter, priority, query], () => (pageIndex.value = 1))
watch(knowledgeQuery, async (value) => {
  const seq = ++searchSeq
  if (!value.trim()) {
    searchResults.value = null
    return
  }
  try {
    const hits = await api('policies/search?q=' + encodeURIComponent(value))
    if (seq === searchSeq)
      searchResults.value = hits
        .map((h) => policies.value.find((p) => p.id === h.id))
        .filter(Boolean)
  } catch (e) {
    if (seq === searchSeq) flash(e.message, true)
  }
})
function keys(e) {
  if (e.key === 'Escape') {
    closeModal()
    mobile.value = false
  }
  if (
    e.key === 'Tab' &&
    (creating.value || detail.value || activePolicy.value)
  ) {
    const nodes = [
      ...document
        .querySelector('[role="dialog"]')
        .querySelectorAll(
          'button:not(:disabled),input,select,textarea,summary',
        ),
    ]
    if (!nodes.length) return
    if (e.shiftKey && document.activeElement === nodes[0]) {
      e.preventDefault()
      nodes.at(-1).focus()
    } else if (!e.shiftKey && document.activeElement === nodes.at(-1)) {
      e.preventDefault()
      nodes[0].focus()
    }
  }
}
watch(
  () => Boolean(detail.value || creating.value || activePolicy.value),
  async (open) => {
    document.body.style.overflow = open ? 'hidden' : ''
    if (open) {
      await nextTick()
      if (!creating.value)
        document.querySelector('[role="dialog"] button')?.focus()
    }
  },
)
onMounted(() => {
  route()
  window.addEventListener('hashchange', route)
  window.addEventListener('keydown', keys)
  window.addEventListener('echo:signed-out', signOut)
  if (session.value) load()
})
onUnmounted(() => {
  clearTimeout(timer)
  window.removeEventListener('echo:signed-out', signOut)
  window.removeEventListener('hashchange', route)
  window.removeEventListener('keydown', keys)
})
</script>
<template>
  <LoginView v-if="!session" @signed-in="signedIn" />
  <div v-else class="shell">
    <div v-if="mobile" class="mobile-overlay" @click="mobile = false"></div>
    <aside class="sidebar" :class="{ expanded: mobile }">
      <a class="brand" href="#overview" aria-label="回声工作台首页"
        ><img src="/echo.svg" alt="" />
        <div>
          <b>回声<span>台</span></b
          ><small>ECHO DESK</small>
        </div></a
      >
      <div class="workspace">
        <div class="workspace-icon"><Layers3 :size="18" /></div>
        <div><strong>售后运营空间</strong><small>电商服务团队</small></div>
      </div>
      <div class="nav-label">工作空间</div>
      <nav>
        <button
          v-for="item in nav"
          :key="item.key"
          :class="{ active: page === item.key }"
          :aria-current="page === item.key ? 'page' : undefined"
          @click="go(item.key)"
        >
          <component :is="item.icon" :size="18" /><span>{{ item.name }}</span
          ><small v-if="item.key === 'tickets'">{{ tickets.length }}</small>
        </button>
      </nav>
      <div class="side-bottom">
        <div class="agent-status">
          <div class="agent-orb"><AudioLines :size="17" /></div>
          <div>
            <strong>Echo Agent</strong
            ><small
              ><i class="dot"></i
              >{{ failure ? '连接异常' : model || '连接中' }}</small
            >
          </div>
        </div>
        <div class="operator">
          <span class="avatar">{{ session.username[0].toUpperCase() }}</span>
          <div><strong>{{ session.username }}</strong><small>{{ writable ? '客服工作席' : '只读账号' }}</small></div>
          <el-button text size="small" @click="signOut">退出</el-button>
        </div>
      </div>
    </aside>
    <main>
      <header class="topbar">
        <div class="crumb">
          <button
            class="mobile-toggle icon-button"
            aria-label="切换导航"
            @click="mobile = !mobile"
          >
            <Menu :size="20" /></button
          ><PanelLeft class="desktop-icon" :size="16" /><span>工作空间</span
          ><ChevronRight :size="13" /><b>{{ name }}</b>
        </div>
        <div class="date"><CalendarDays :size="15" />{{ dateLabel }}</div>
      </header>
      <div class="content">
        <div v-if="loading && page === 'overview'" role="status" aria-label="正在载入工作台概览">
          <el-skeleton :animated="!reducedMotion">
            <template #template>
              <el-skeleton-item variant="rect" class="hero-placeholder" />
              <div class="metrics">
                <el-skeleton-item v-for="i in 4" :key="i" variant="rect" class="metric-placeholder" />
              </div>
              <div class="charts">
                <el-skeleton-item v-for="i in 2" :key="i" variant="rect" class="chart-placeholder" />
              </div>
            </template>
          </el-skeleton>
        </div>
        <div v-else-if="loading" class="blank">
          <LoaderCircle class="spin" />正在载入工作空间…
        </div>
        <div v-else-if="failure" class="blank">
          <p>{{ failure }}</p>
          <button class="primary" @click="load">
            <RefreshCw :size="15" />重新连接
          </button>
        </div>
        <template v-else>
          <template v-if="page === 'overview'">
            <m.section
              class="hero"
              :initial="reducedMotion ? false : { opacity: 0, y: 8 }"
              :animate="{ opacity: 1, y: 0 }"
              :transition="{ duration: 0.26 }"
            >
              <WaveArt />
              <div class="hero-content">
                <h1>售后运营总览</h1>
                <p>
                  今日新增
                  <b>{{
                    tickets.filter((t) => t.created.startsWith(today)).length
                  }}</b>
                  个工单，当前有
                  <b>{{ count('REVIEW') }}</b> 个处理方案等待审核。
                </p>
                <button class="lime" v-if="writable" @click="openCreate">
                  <Plus :size="16" />新建工单
                </button>
              </div>
            </m.section>
            <div class="metrics">
              <m.button
                v-for="(m, index) in metrics"
                :key="m.filter"
                class="metric"
                :initial="reducedMotion ? false : { opacity: 0, y: 8 }"
                :animate="{ opacity: 1, y: 0 }"
                :transition="{ duration: 0.23, delay: reducedMotion ? 0 : index * 0.035 }"
                @click="go('tickets', m.filter)"
              >
                <div class="metric-top">
                  <span class="metric-icon" :class="m.tone"
                    ><component :is="m.icon" :size="17" /></span
                  ><span>{{ m.title }}</span
                  ><ArrowUpRight class="metric-link" :size="14" />
                </div>
                <strong>{{ m.value }}</strong
                ><small>{{ m.foot }}</small>
              </m.button>
            </div>
            <div class="charts">
              <TrendChart :tickets="tickets" />
              <section class="panel distribution">
                <div class="panel-head">
                  <h2><ChartPie :size="17" />状态分布</h2>
                  <span class="muted tiny">全部工单</span>
                </div>
                <div class="dist-body">
                  <div class="donut" :style="{ background: donut }">
                    <div>
                      <strong>{{ tickets.length }}</strong
                      ><small>工单总数</small>
                    </div>
                  </div>
                  <div class="dist-legend">
                    <button
                      v-for="s in distribution"
                      :key="s.key"
                      @click="go('tickets', s.key)"
                    >
                      <i :style="{ background: s.color }"></i
                      ><span>{{ s.name }}</span
                      ><b>{{ s.n }}</b>
                    </button>
                  </div>
                </div>
              </section>
            </div></template
          >
          <template v-if="page === 'tickets' || page === 'overview'"
            ><div v-if="page === 'tickets'" class="page-title">
              <div>
                <h1>工单中心</h1>
                <p>
                  共 {{ tickets.length }} 个工单 ·
                  {{ count('REVIEW') }} 个待审核
                </p>
              </div>
              <button class="primary" v-if="writable" @click="openCreate">
                <Plus :size="16" />新建工单
              </button>
            </div>
            <section class="panel table-card">
              <div class="panel-head">
                <h2>
                  <Inbox :size="17" />{{
                    page === 'overview' ? '最近工单' : '工单队列'
                  }}
                </h2>
                <button
                  v-if="page === 'overview'"
                  class="text-btn"
                  @click="go('tickets')"
                >
                  查看全部 <ArrowRight :size="14" /></button
                ><span v-else class="muted tiny"
                  >{{ filtered.length }} 条结果</span
                >
              </div>
              <div v-if="page === 'tickets'" class="filters">
                <label class="search"
                  ><Search :size="16" /><input
                    v-model="query"
                    placeholder="搜索工单、订单或客户"
                    aria-label="搜索工单" /></label
                ><select v-model="filter" aria-label="按状态筛选">
                  <option value="ALL">全部状态</option>
                  <option v-for="(s, k) in states" :value="k">
                    {{ s.name }}
                  </option>
                  <option value="CLOSED">全部已办结</option></select
                ><select v-model="priority" aria-label="按优先级筛选">
                  <option value="ALL">全部优先级</option>
                  <option value="HIGH">高优先级</option>
                  <option value="NORMAL">普通优先级</option>
                </select>
              </div>
              <div class="table-scroll">
                <table>
                  <thead>
                    <tr>
                      <th>工单信息</th>
                      <th>客户</th>
                      <th>优先级</th>
                      <th>处理状态</th>
                      <th>创建时间</th>
                      <th></th>
                    </tr>
                  </thead>
                  <tbody>
                    <tr v-for="t in rows" :key="t.id" @click="openTicket(t.id)">
                      <td>
                        <button
                          class="ticket-link"
                          @click.stop="openTicket(t.id)"
                        >
                          {{ t.title }}</button
                        ><small class="mono">{{ ticketNo(t.id) }}</small>
                      </td>
                      <td>{{ t.customer }}</td>
                      <td>
                        <span class="priority" :class="t.priority"
                          ><i></i
                          >{{
                            t.priority === 'HIGH' ? '高优先级' : '普通'
                          }}</span
                        >
                      </td>
                      <td>
                        <span class="pill" :class="t.status">{{
                          states[t.status].name
                        }}</span>
                      </td>
                      <td class="time">{{ stamp(t.created) }}</td>
                      <td><ChevronRight :size="14" /></td>
                    </tr>
                  </tbody>
                </table>
              </div>
              <div v-if="!rows.length" class="empty">
                <Inbox />没有符合条件的工单
              </div>
              <div v-if="page === 'tickets'" class="pagination">
                <span>第 {{ pageIndex }} / {{ totalPages }} 页</span
                ><button
                  class="icon-button"
                  aria-label="上一页"
                  :disabled="pageIndex <= 1"
                  @click="pageIndex--"
                >
                  <ChevronLeft :size="16" /></button
                ><button
                  class="icon-button"
                  aria-label="下一页"
                  :disabled="pageIndex >= totalPages"
                  @click="pageIndex++"
                >
                  <ChevronRight :size="16" />
                </button>
              </div></section
          ></template>
          <template v-if="page === 'policies'"
            ><div class="page-title">
              <div>
                <h1>政策知识库</h1>
                <p>Agent 引用的 {{ policies.length }} 篇演示商城售后政策</p>
              </div>
            </div>
            <el-button v-if="session.role === 'ADMIN'" :loading="indexing" @click="reindex">同步向量知识库</el-button>
            <label class="search library-search"
              ><Search :size="16" /><input
                v-model="knowledgeQuery"
                placeholder="输入客户诉求，检索相关政策"
                aria-label="检索政策"
            /></label>
            <div class="policy-grid">
              <button
                v-for="p in searchResults ?? policies"
                :key="p.id"
                class="policy-card panel"
                @click="openPolicy(p, $event.currentTarget)"
              >
                <div>
                  <span class="metric-icon green"><BookOpen :size="18" /></span
                  ><small class="mono">{{ p.id }}</small>
                </div>
                <h2>{{ p.title }}</h2>
                <p>{{ p.body }}</p>
                <span class="policy-cat"
                  >{{ p.category }}<ArrowUpRight :size="14"
                /></span>
              </button>
            </div>
            <div v-if="searchResults?.length === 0" class="empty">
              没有匹配的政策
            </div></template
          >
          <template v-if="page === 'events'"
            ><div class="page-title">
              <div>
                <h1>运行日志</h1>
                <p>最近 {{ events.length }} 条工单操作与 Agent 运行记录</p>
              </div>
              <select v-model="logType" aria-label="操作来源">
                <option v-for="v in ['全部', 'Agent', '客服']">{{ v }}</option>
              </select>
            </div>
            <section class="panel logs">
              <button
                v-for="e in visibleEvents"
                :key="e.id"
                @click="openTicket(e.ticketId)"
              >
                <span
                  class="metric-icon"
                  :class="e.actor === 'Agent' ? 'green' : 'blue'"
                  ><component
                    :is="e.actor === 'Agent' ? AudioLines : Headphones"
                    :size="17"
                /></span>
                <div>
                  <strong
                    >{{ e.action }}
                    <small>{{ ticketNo(e.ticketId) }}</small></strong
                  >
                  <p>{{ e.note }}</p>
                </div>
                <time>{{ stamp(e.occurred) }}</time>
              </button>
              <div v-if="!visibleEvents.length" class="empty">暂无记录</div>
            </section></template
          >
        </template>
      </div>
    </main>
  </div>
  <TicketDetail
    v-if="session && detail"
    :data="detail" :writable="writable"
    :busy="busy"
    @close="closeModal"
    @command="act"
  />
  <div v-if="session && creating" class="shade centered" @click.self="closeModal">
    <form
      class="modal"
      role="dialog"
      aria-modal="true"
      aria-labelledby="new-title"
      @submit.prevent="create"
    >
      <div class="panel-head">
        <h2 id="new-title"><Plus :size="18" />新建售后工单</h2>
        <button
          type="button"
          class="icon-button"
          aria-label="关闭新建工单"
          @click="closeModal"
        >
          <X :size="18" />
        </button>
      </div>
      <div class="form-body">
        <label class="field"
          >关联订单<select required v-model="form.orderId">
            <option disabled value="">选择客户订单</option>
            <option v-for="o in orders" :value="o.id">
              {{ o.id }} · {{ o.customer }} · {{ o.product }}
            </option>
          </select></label
        ><label class="field"
          >工单标题<input
            ref="newTitle"
            required
            maxlength="100"
            v-model.trim="form.title"
            placeholder="例如：耳机到货后无法开机" /></label
        ><label class="field"
          >客户诉求<textarea
            required
            v-model.trim="form.detail"
            maxlength="2000"
            rows="4"
            placeholder="描述问题、已核实的信息和期望的处理方式"
          ></textarea></label
        ><label class="field"
          >优先级<select v-model="form.priority">
            <option value="NORMAL">普通</option>
            <option value="HIGH">高优先级</option>
          </select></label
        >
        <p v-if="formError" class="error-text">{{ formError }}</p>
      </div>
      <footer>
        <button
          type="button"
          class="secondary"
          :disabled="busy"
          @click="closeModal"
        >
          取消</button
        ><button class="primary" :disabled="busy">
          {{ busy ? '保存中…' : '创建工单' }}<ArrowRight :size="15" />
        </button>
      </footer>
    </form>
  </div>
  <div v-if="session && activePolicy" class="shade centered" @click.self="closeModal">
    <section
      class="modal"
      role="dialog"
      aria-modal="true"
      aria-labelledby="policy-title"
    >
      <div class="panel-head">
        <span class="mono">{{ activePolicy.id }}</span
        ><button class="icon-button" aria-label="关闭政策" @click="closeModal">
          <X :size="18" />
        </button>
      </div>
      <div class="form-body">
        <h2 id="policy-title">{{ activePolicy.title }}</h2>
        <p>{{ activePolicy.body }}</p>
        <small class="muted">检索关键词 · {{ activePolicy.keywords }}</small>
      </div>
    </section>
  </div>
  <div v-if="toast" class="toast" role="status" :class="{ error: isError }">
    <component :is="isError ? X : Check" :size="16" />{{ toast }}
  </div>
</template>
