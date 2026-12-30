<script setup>
import { computed, ref, watch } from 'vue'
import {
  X,
  AudioLines,
  ArrowRight,
  ClipboardList,
  BookOpen,
  Package,
  History,
  LoaderCircle,
  BadgeCheck,
} from 'lucide-vue-next'
import { states, stamp, ticketNo } from './data'
const props = defineProps({ data: Object, busy: Boolean, writable: Boolean })
const emit = defineEmits(['close', 'command'])
const isToolCall = (line) => /^(lookup_current_order|search_policies|search_ticket_history) · /.test(line)
const toolCalls = computed(() => (props.data.analysis?.checks ?? []).filter(isToolCall))
const businessChecks = computed(() => (props.data.analysis?.checks ?? []).filter(line => !isToolCall(line)))
const phases = { awaiting_review: '等待人工审核', approve: '审核通过，流程结束', reject: '已驳回，流程结束', 'request-info': '等待补件，下次重新分析' }
const action = ref('approve'),
  note = ref('')
watch(
  () => props.data,
  (d) => {
    action.value = 'approve'
    note.value = d.analysis?.draft || ''
  },
  { immediate: true },
)
function choose(value) {
  action.value = value
  note.value = value === 'approve' ? props.data.analysis?.draft || '' : ''
}
</script>
<template>
  <div class="shade" @click.self="!busy && emit('close')">
    <section
      class="drawer"
      role="dialog"
      aria-modal="true"
      aria-labelledby="detail-heading"
    >
      <div class="drawer-top">
        <span class="mono">{{ ticketNo(data.ticket.id) }}</span
        ><button
          class="icon-button"
          aria-label="关闭详情"
          :disabled="busy"
          @click="emit('close')"
        >
          <X :size="19" />
        </button>
      </div>
      <div class="drawer-body">
        <div class="chips">
          <span class="pill" :class="data.ticket.status">{{
            states[data.ticket.status].name
          }}</span
          ><span class="priority" :class="data.ticket.priority">{{
            data.ticket.priority === 'HIGH' ? '高优先级' : '普通优先级'
          }}</span>
        </div>
        <h2 id="detail-heading" class="detail-title">
          {{ data.ticket.title }}
        </h2>
        <p class="description">{{ data.description }}</p>
        <section class="detail-section">
          <h3><Package />关联订单</h3>
          <div class="order-box">
            <strong>{{ data.order.product }}</strong
            ><span class="mono">{{ data.order.id }}</span
            ><span>{{ data.order.customer }} · {{ data.order.logistics }}</span
            ><strong>¥{{ data.order.amount }}</strong>
          </div>
        </section>
        <section class="analysis-box">
          <h3>
            <AudioLines />Agent 研判
            <small v-if="data.analysis">{{ data.analysis.mode }}{{ data.analysis.retrieval ? ' · ' + data.analysis.retrieval : '' }}</small>
          </h3>
          <template v-if="data.analysis"
            ><strong>{{ data.analysis.recommendation }}</strong>
            <ul>
              <li v-for="c in businessChecks" :key="c">{{ c }}</li>
            </ul>
            <section v-if="data.analysis.graph" class="graph-run">
              <h4>LangGraph 执行记录</h4>
              <dl>
                <dt>处理路径</dt><dd>{{ data.analysis.graph.route === 'deep' ? '复杂工单 · Deep Agents' : '普通工单 · LangChain' }}</dd>
                <dt>检查点</dt><dd><code>{{ data.analysis.graph.thread }}</code></dd>
                <dt>审核节点</dt><dd>{{ phases[data.analysis.graph.phase] }}</dd>
              </dl>
              <details v-if="data.analysis.graph.plan.length" open>
                <summary>核验计划</summary>
                <ol><li v-for="(step,i) in data.analysis.graph.plan" :key="i">{{ step }}</li></ol>
              </details>
            </section>
            <details v-if="toolCalls.length" open>
              <summary>模型工具调用 · {{ toolCalls.length }} 次</summary>
              <ul class="tool-calls">
                <li v-for="line in toolCalls" :key="line">
                  <code>{{ line.split(' · ')[0] }}</code>
                  <div>{{ line.split(' · ').slice(1, -1).join(' · ') }}</div>
                  <small>调用编号 {{ line.split(' · ').at(-1) }}</small>
                </li>
              </ul>
            </details>
            <details v-for="c in data.analysis.citations" :key="c.id">
              <summary>
                <BookOpen :size="14" /> {{ c.id }} · {{ c.title }}
              </summary>
              <p>{{ c.excerpt }}</p>
            </details>
            <div v-if="!data.analysis.citations.length" class="muted">
              未检索到相关政策
            </div>
            <details>
              <summary><ClipboardList :size="14" /> 查看回复草稿</summary>
              <p>{{ data.analysis.draft }}</p>
            </details></template
          >
          <template v-else
            ><p>读取关联订单，检索售后政策并生成可审核的处理建议。</p>
            <button
              v-if="writable && data.ticket.status === 'NEW'"
              class="primary"
              :disabled="busy"
              @click="emit('command', 'analyze', '')"
            >
              <component
                :is="busy ? LoaderCircle : AudioLines"
                :class="{ spin: busy }"
                :size="16"
              />{{ busy ? '正在分析…' : '运行 Agent' }}
            </button></template
          >
        </section>
        <section
          v-if="
            writable && (data.ticket.status === 'REVIEW' || data.ticket.status === 'INFO')
          "
          class="detail-section"
        >
          <h3>
            <BadgeCheck />{{
              data.ticket.status === 'INFO' ? '补充材料' : '人工审核'
            }}
          </h3>
          <div v-if="data.ticket.status === 'REVIEW'" class="segments">
            <button
              v-for="[key, label] in [
                ['approve', '通过'],
                ['request-info', '请求补充'],
                ['reject', '驳回'],
              ]"
              :class="{ chosen: action === key }"
              @click="choose(key)"
            >
              {{ label }}
            </button>
          </div>
          <label class="field"
            >{{ data.ticket.status === 'INFO' ? '补充说明' : '处理说明'
            }}<textarea
              v-model="note"
              rows="3"
              maxlength="1800"
              placeholder="填写核实结果或需要补充的材料"
            ></textarea>
          </label>
          <button
            class="primary"
            :disabled="busy || !note.trim()"
            @click="
              emit(
                'command',
                data.ticket.status === 'INFO' ? 'supplement' : action,
                note,
              )
            "
          >
            {{ data.ticket.status === 'INFO' ? '提交补充材料' : '提交审核结果'
            }}<ArrowRight :size="15" />
          </button>
        </section>
        <section class="detail-section">
          <h3><History />处理记录</h3>
          <div class="timeline">
            <article v-for="e in data.events" :key="e.id">
              <strong>{{ e.action }}</strong
              ><small>{{ e.actor }} · {{ stamp(e.occurred) }}</small>
              <p>{{ e.note }}</p>
            </article>
          </div>
        </section>
      </div>
    </section>
  </div>
</template>

<style scoped>
.graph-run { border-top: 1px solid #dce6d7; margin-top: 12px; padding-top: 9px; }
.graph-run h4 { margin: 0 0 6px; }
.graph-run dl { display: grid; grid-template-columns: auto 1fr; gap: 4px 12px; font-size: 12px; }
.graph-run dt { color: #647569; }
.graph-run dd { margin: 0; }
.graph-run ol { padding-left: 21px; }
.tool-calls { overflow-wrap: anywhere; }
.tool-calls li + li { margin-top: 0.6rem; }
.tool-calls small { display: block; color: #526656; }
</style>
