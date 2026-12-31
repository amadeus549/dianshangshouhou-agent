<script setup>
import { computed, ref, watch } from 'vue'
import { ArrowRight, BadgeCheck, Check, Clock3, FileText, History, LoaderCircle, Package, Plus, X } from 'lucide-vue-next'
import { m, useReducedMotion } from 'motion-v'
import { states, stamp, ticketNo } from './data'
import TicketAnalysis from './TicketAnalysis.vue'
import TicketPolicyAssistant from './TicketPolicyAssistant.vue'

const props = defineProps({ data: Object, busy: Boolean, writable: Boolean })
const emit = defineEmits(['close', 'command'])
const reducedMotion = useReducedMotion()
const reviewChoices = [
  { key: 'approve', label: '通过', icon: Check, placeholder: '写明核实结果和确认的处理方案' },
  { key: 'request-info', label: '请求补充', icon: Plus, placeholder: '写明客户需要补充的材料' },
  { key: 'reject', label: '驳回', icon: X, placeholder: '写明驳回原因和依据' },
]
const action = ref('approve')
const notes = ref({})
const noteInput = ref(null)
const status = computed(() => props.data.ticket.status)
const pendingSupplement = computed(() => status.value === 'INFO')
const canReview = computed(() => props.writable && (status.value === 'REVIEW' || pendingSupplement.value))
const canAnalyze = computed(() => props.writable && status.value === 'NEW')
const currentAction = computed(() => pendingSupplement.value ? 'supplement' : action.value)
const note = computed({
  get: () => notes.value[currentAction.value] ?? '',
  set: (value) => { notes.value[currentAction.value] = value },
})
const placeholder = computed(() => pendingSupplement.value
  ? '记录客户补充的信息或凭证'
  : reviewChoices.find((choice) => choice.key === action.value).placeholder)
const showDraftButton = computed(() => currentAction.value === 'approve'
  && !!props.data.analysis?.draft && note.value !== props.data.analysis.draft)
const reviewLabel = computed(() => pendingSupplement.value
  ? '补充材料'
  : ({ DONE: '审核已通过', REJECTED: '申请已驳回', NEW: '等待 AI 分析' })[status.value] || '人工审核')
const amount = new Intl.NumberFormat('zh-CN', { style: 'currency', currency: 'CNY' })

watch(() => props.data, (data) => {
  action.value = 'approve'
  notes.value = { approve: data.analysis?.draft || '' }
}, { immediate: true })

function submitReview() {
  if (canReview.value && !props.busy && note.value.trim()) emit('command', currentAction.value, note.value)
}
</script>

<template>
  <div class="shade ticket-shade" @click.self="!busy && emit('close')">
    <m.section
      class="drawer ticket-drawer"
      role="dialog"
      aria-modal="true"
      aria-labelledby="detail-heading"
      :initial="reducedMotion ? false : { opacity: 0, x: 16 }"
      :animate="{ opacity: 1, x: 0 }"
      :transition="{ duration: 0.22 }"
    >
      <header class="drawer-top ticket-drawer-top">
        <div class="chips">
          <span class="ticket-id mono">{{ ticketNo(data.ticket.id) }}</span>
          <span class="pill" :class="status">{{ states[status].name }}</span>
          <span class="priority" :class="data.ticket.priority">
            {{ data.ticket.priority === 'HIGH' ? '高优先级' : '普通优先级' }}
          </span>
        </div>
        <button class="icon-button" aria-label="关闭详情" :disabled="busy" @click="emit('close')">
          <X :size="19" />
        </button>
      </header>

      <div class="drawer-body ticket-drawer-body">
        <div class="ticket-intro">
          <h2 id="detail-heading" class="detail-title">{{ data.ticket.title }}</h2>
          <span class="ticket-created"><Clock3 :size="13" />{{ stamp(data.ticket.created) }} 创建</span>
          <button v-if="canReview" class="text-btn review-jump" :disabled="busy" @click="noteInput?.focus()">
            {{ pendingSupplement ? '填写补充材料' : '填写审核' }} <ArrowRight :size="14" />
          </button>
        </div>

        <div class="ticket-context">
          <section aria-labelledby="request-heading" class="context-card">
            <h3 id="request-heading"><FileText :size="16" />客户诉求</h3>
            <p class="description">{{ data.description }}</p>
          </section>
          <section aria-labelledby="order-heading" class="context-card">
            <h3 id="order-heading"><Package :size="16" />关联订单 <code>{{ data.order.id }}</code></h3>
            <div class="order-facts">
              <strong>{{ data.order.product }}</strong><b>{{ amount.format(data.order.amount) }}</b>
              <span>{{ data.order.customer }} · {{ data.order.logistics }}</span>
              <span v-if="data.order.delivered">{{ data.order.delivered }} 签收</span>
            </div>
          </section>
        </div>

        <div class="ticket-detail-grid">
          <div class="ticket-analysis-stack">
            <TicketAnalysis
              :analysis="data.analysis"
              :waiting="pendingSupplement"
              :busy="busy"
              :can-analyze="canAnalyze"
              @analyze="emit('command', 'analyze', '')"
            />
            <TicketPolicyAssistant :key="data.ticket.id" :ticket-id="data.ticket.id" :writable="writable" />
          </div>

          <aside class="ticket-review-rail">
            <section class="review-card" aria-labelledby="review-heading">
              <header class="review-card-head">
                <BadgeCheck :size="19" />
                <h3 id="review-heading">{{ reviewLabel }}</h3>
              </header>

              <form v-if="canReview" class="review-form" @submit.prevent="submitReview">
                <div v-if="!pendingSupplement" class="review-choices" role="group" aria-label="审核结论">
                  <button
                    v-for="choice in reviewChoices"
                    :key="choice.key"
                    type="button"
                    :disabled="busy"
                    :aria-pressed="action === choice.key"
                    :data-action="choice.key"
                    @click="action = choice.key"
                  >
                    <component :is="choice.icon" :size="14" aria-hidden="true" />{{ choice.label }}
                  </button>
                </div>
                <div class="review-note-label">
                  <label for="review-note">{{ pendingSupplement ? '补充说明' : '审核说明' }}</label>
                  <button v-if="showDraftButton" type="button" class="text-btn" :disabled="busy" @click="note = data.analysis.draft">
                    使用 AI 草稿
                  </button>
                </div>
                <textarea
                  id="review-note"
                  ref="noteInput"
                  v-model="note"
                  :disabled="busy"
                  :placeholder="placeholder"
                  rows="4"
                  maxlength="1800"
                ></textarea>
                <div class="review-submit">
                  <small>{{ note.length }} / 1800</small>
                  <button class="primary" :disabled="busy || !note.trim()" :data-action="currentAction">
                    {{ pendingSupplement ? '提交补充材料' : '提交审核结果' }}
                    <component :is="busy ? LoaderCircle : ArrowRight" :class="{ spin: busy }" :size="15" />
                  </button>
                </div>
              </form>
              <p v-else-if="!writable && (status === 'REVIEW' || pendingSupplement)" class="review-note">
                当前账号可查看工单与处理记录。
              </p>
              <p v-else-if="status === 'NEW'" class="review-note">分析完成后，可在这里选择审核结论。</p>
              <p v-else class="review-note">人工决定已保存，可在处理记录中查看审核说明。</p>
            </section>

            <section class="history-card" aria-labelledby="history-heading">
              <h3 id="history-heading"><History :size="17" />处理记录</h3>
              <div class="ticket-timeline">
                <article v-for="e in data.events" :key="e.id">
                  <div><strong>{{ e.action }}</strong><small>{{ e.actor }} · {{ stamp(e.occurred) }}</small></div>
                  <p>{{ e.note }}</p>
                </article>
              </div>
            </section>
          </aside>
        </div>
      </div>
    </m.section>
  </div>
</template>

<style scoped>
.ticket-shade { background: #10251c70; }
.ticket-drawer { width: min(1054px, 100%); background: #f7f9f5; }
.ticket-drawer-top { flex: none; background: #fff; padding: 11px 22px; }
.ticket-id { color: #295840; font-weight: 750; padding: 3px 7px; background: #edf4ed; border-radius: 5px; }
.ticket-drawer-body { min-height: 0; padding: 21px 22px 26px; overscroll-behavior: contain; }
.ticket-intro { display: flex; align-items: baseline; justify-content: space-between; gap: 12px; }
.detail-title { margin: 0 0 13px; font-size: clamp(20px, 2.2vw, 29px); line-height: 1.35; overflow-wrap: anywhere; }
.ticket-created { display: inline-flex; gap: 5px; align-items: center; flex: none; color: #607466; font-size: 11px; }
.review-jump { display: none; }
.ticket-context, .ticket-detail-grid { display: grid; grid-template-columns: minmax(0, 1.65fr) minmax(0, 1fr); gap: 15px; }
.ticket-context { margin-bottom: 15px; }
.context-card, .review-card, .history-card { min-width: 0; background: #fff; border: 1px solid #dfe7de; border-radius: 14px; }
.context-card { padding: 11px 14px; }
.context-card h3, .review-card-head, .history-card h3 {
  display: flex; align-items: center; gap: 7px; color: #345746;
}
.context-card h3 { font-size: 13px; margin-bottom: 5px; }
.context-card h3 code { margin-left: auto; font-size: 10px; color: #647d6c; }
.context-card p { margin: 0; overflow-wrap: anywhere; color: #4a6053; }
.order-facts { display: grid; grid-template-columns: minmax(0, 1fr) max-content; gap: 2px 6px; align-items: baseline; font-size: 13px; }
.order-facts b, .order-facts span:last-child:not(:nth-child(3)) { text-align: right; }
.order-facts span { color: #607466; font-size: 11px; }
.ticket-detail-grid { align-items: start; }
.ticket-analysis-stack, .ticket-review-rail { display: grid; min-width: 0; align-content: start; gap: 14px; }
.review-card { overflow: hidden; }
.review-card-head { padding: 13px 15px; background: #f2f6ef; border-bottom: 1px solid #e3ebe1; }
.review-card-head h3, .history-card h3 { font-size: 15px; color: #2e4639; }
.review-form { padding: 13px 15px; }
.review-choices { display: grid; grid-template-columns: 1fr 1.25fr 1fr; gap: 5px; margin-bottom: 13px; }
.review-choices button {
  display: flex; align-items: center; justify-content: center; gap: 4px; padding: 7px 4px;
  min-width: 0; border: 1px solid #e3e9e1; border-radius: 7px; color: #486255; background: #fbfcfa;
  font-size: 12px; font-weight: 650; white-space: nowrap;
}
.review-choices button:hover:not(:disabled) { background: #f0f5ee; }
.review-choices button[aria-pressed="true"] { border-color: #9aba9e; color: #1d5e43; background: #e7f2e7; }
.review-choices button[aria-pressed="true"][data-action="request-info"] { color: #815615; border-color: #e8c788; background: #fff5df; }
.review-choices button[aria-pressed="true"][data-action="reject"] { color: #913f36; border-color: #e2afa8; background: #fbecea; }
.review-note-label { display: flex; align-items: center; justify-content: space-between; gap: 5px; margin: 0 0 5px; color: #42604f; font-size: 12px; font-weight: 700; }
.review-form textarea { width: 100%; min-height: 100px; resize: vertical; font-size: 12px; line-height: 1.65; }
.review-submit { display: flex; gap: 6px; align-items: center; justify-content: space-between; flex-wrap: wrap; margin-top: 6px; }
.review-submit small { color: #68796d; font-variant-numeric: tabular-nums; }
.review-submit .primary { margin-left: auto; }
.review-submit [data-action="reject"] { background: #903e36; }
.review-submit [data-action="reject"]:hover:not(:disabled) { background: #753028; }
.review-note { color: #5e7264; padding: 11px 15px; font-size: 12px; }
.history-card { padding: 12px 15px 3px; }
.history-card h3 { margin-bottom: 11px; }
.ticket-timeline { margin-left: 4px; }
.ticket-timeline article { position: relative; border-left: 1px solid #d9e5d8; padding: 0 0 12px 12px; }
.ticket-timeline article::before {
  content: ''; position: absolute; top: 6px; left: -4px; width: 7px; height: 7px;
  border-radius: 50%; background: #77a18a; border: 1px solid white;
}
.ticket-timeline article:first-child::before { background: #286649; }
.ticket-timeline article > div { display: flex; justify-content: space-between; align-items: baseline; gap: 3px 8px; flex-wrap: wrap; }
.ticket-timeline strong { font-size: 12px; }
.ticket-timeline small { font-size: 10px; color: #627568; }
.ticket-timeline p { margin-top: 3px; color: #536959; font-size: 11px; white-space: pre-wrap; overflow-wrap: anywhere; }
@media (max-width: 750px) {
  .ticket-context, .ticket-detail-grid { grid-template-columns: minmax(0, 1fr); gap: 11px; }
  .ticket-analysis-stack, .ticket-review-rail { gap: 11px; }
  .ticket-intro { display: block; margin-bottom: 12px; }
  .detail-title { margin-bottom: 4px; }
  .review-jump { display: inline-flex; margin-left: 8px; padding: 2px 6px; }
  .ticket-drawer-top, .ticket-drawer-body { padding-left: 14px; padding-right: 14px; }
}
</style>
