<script setup>
import { computed } from 'vue'
import { AudioLines, BookOpen, CheckCircle2, ChevronDown, ClipboardList, LoaderCircle, Wrench } from 'lucide-vue-next'

const props = defineProps({ analysis: Object, waiting: Boolean, busy: Boolean, canAnalyze: Boolean })
const emit = defineEmits(['analyze'])
const toolLabels = {
  lookup_current_order: '核对当前订单',
  search_policies: '检索售后政策',
  search_ticket_history: '查询同订单历史',
}
const phases = {
  awaiting_review: '等待人工审核',
  approve: '审核通过，流程结束',
  reject: '已驳回，流程结束',
  'request-info': '等待补件，下次重新分析',
}
const checks = computed(() => {
  const validations = []
  const tools = []
  for (const line of props.analysis?.checks ?? []) {
    const [name, ...parts] = line.split(' · ')
    if (Object.hasOwn(toolLabels, name) && parts.length > 1) {
      tools.push({ name, label: toolLabels[name], id: parts.pop(), result: parts.join(' · ') })
    } else {
      validations.push(line)
    }
  }
  return { validations, tools }
})
</script>

<template>
  <section class="analysis-card" aria-labelledby="analysis-heading" :aria-busy="busy && canAnalyze">
    <header class="analysis-heading">
      <span class="analysis-icon"><AudioLines :size="21" aria-hidden="true" /></span>
      <div>
        <h3 id="analysis-heading">AI 分析</h3>
        <p v-if="analysis">{{ analysis.retrieval ? analysis.mode + ' · ' + analysis.retrieval : analysis.mode }}</p>
        <p v-else>{{ waiting ? '等待补充材料' : '等待分析' }}</p>
      </div>
      <span v-if="analysis?.intent" class="intent">{{ analysis.intent }}</span>
    </header>

    <template v-if="analysis">
      <div class="recommendation">
        <h4>处理建议</h4>
        <p>{{ analysis.recommendation }}</p>
      </div>

      <section class="evidence" aria-labelledby="policy-citations-heading">
        <h4 id="policy-citations-heading"><BookOpen :size="16" />政策引用 <span>{{ analysis.citations.length }}</span></h4>
        <p v-if="!analysis.citations.length" class="analysis-empty">未检索到匹配政策，请在审核前核对适用规则。</p>
        <details
          v-for="(citation, index) in analysis.citations"
          :key="citation.id"
          class="citation"
          :open="index === 0"
        >
          <summary>
            <code>{{ citation.id }}</code>
            <strong>{{ citation.title }}</strong>
            <ChevronDown :size="15" class="expand-icon" aria-hidden="true" />
          </summary>
          <blockquote>{{ citation.excerpt }}</blockquote>
        </details>
      </section>

      <details class="evidence fold">
        <summary><ClipboardList :size="16" />AI 回复草稿 <ChevronDown :size="15" class="expand-icon" /></summary>
        <p class="draft">{{ analysis.draft }}</p>
      </details>

      <details v-if="checks.validations.length || checks.tools.length || analysis.graph" class="evidence fold">
        <summary>
          <Wrench :size="16" />核验与工具记录
          <span v-if="checks.tools.length" class="tool-count">{{ checks.tools.length }} 次调用</span>
          <ChevronDown :size="15" class="expand-icon" />
        </summary>
        <ul v-if="checks.validations.length" class="validations">
          <li v-for="item in checks.validations" :key="item"><CheckCircle2 :size="14" />{{ item }}</li>
        </ul>
        <ul v-if="checks.tools.length" class="tool-calls">
          <li v-for="tool in checks.tools" :key="tool.id">
            <strong>{{ tool.label }}</strong>
            <p>{{ tool.result }}</p>
            <small><code>{{ tool.name }}</code> · {{ tool.id }}</small>
          </li>
        </ul>
        <div v-if="analysis.graph" class="graph-details">
          <strong>LangGraph 记录</strong>
          <p>{{ analysis.graph.route === 'deep' ? 'Deep Agents' : 'LangChain' }} · {{ phases[analysis.graph.phase] }}</p>
          <code>{{ analysis.graph.thread }}</code>
          <ol v-if="analysis.graph.plan?.length">
            <li v-for="(step, index) in analysis.graph.plan" :key="index">{{ step }}</li>
          </ol>
        </div>
      </details>
    </template>

    <div v-else class="analysis-pending" aria-live="polite">
      <p v-if="waiting">补充材料提交后，可以重新发起分析。</p>
      <p v-else>Agent 会核对订单、检索相关政策，并生成供客服审核的回复草稿。</p>
      <button v-if="canAnalyze" class="primary" :disabled="busy" @click="emit('analyze')">
        <component :is="busy ? LoaderCircle : AudioLines" :class="{ spin: busy }" :size="17" />
        {{ busy ? '正在分析…' : '运行 Agent' }}
      </button>
    </div>
  </section>
</template>

<style scoped>
.analysis-card {
  min-width: 0;
  border: 1px solid #dce5dc;
  border-radius: 15px;
  background: #fff;
  overflow: hidden;
}
.analysis-heading {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 18px 20px;
  background: linear-gradient(110deg, #f0f7ef, #fafcf9);
  border-bottom: 1px solid #e3ebe1;
}
.analysis-icon {
  display: grid;
  place-items: center;
  width: 40px;
  height: 40px;
  flex: none;
  border-radius: 11px;
  background: #dceee0;
  color: #236449;
}
.analysis-heading h3 { font-size: 17px; line-height: 1.3; }
.analysis-heading p { color: #536e5d; font-size: 11px; margin-top: 3px; }
.intent {
  flex: none;
  margin-left: auto;
  border-radius: 6px;
  padding: 4px 8px;
  background: #e7f2e8;
  color: #2a694d;
  font-size: 11px;
  font-weight: 650;
}
.recommendation { margin: 18px 20px 5px; padding: 11px 14px; border-left: 3px solid #629777; background: #f5f8f3; }
.recommendation h4 { margin: 0 0 3px; font-size: 11px; color: #50705c; }
.recommendation p { font-size: 15px; font-weight: 650; color: #203b2e; overflow-wrap: anywhere; }
.evidence { margin: 0 20px; padding: 15px 0; }
.evidence h4, .fold > summary {
  display: flex;
  align-items: center;
  gap: 7px;
  margin: 0 0 9px;
  color: #334d40;
  font-size: 13px;
  font-weight: 700;
}
.evidence h4 span, .tool-count { border-radius: 5px; padding: 0 5px; background: #eef3ee; color: #55705e; font-size: 10px; }
.citation { border: 1px solid #e4e9e2; border-radius: 8px; overflow: hidden; }
.citation + .citation { margin-top: 6px; }
.citation summary, .fold > summary { cursor: pointer; list-style: none; }
.citation summary::-webkit-details-marker, .fold > summary::-webkit-details-marker { display: none; }
.citation summary { display: flex; align-items: center; gap: 8px; padding: 9px 11px; background: #fbfcfa; }
.citation summary strong { font-size: 12px; font-weight: 650; }
.citation summary:hover { background: #f2f7f1; }
.citation code { flex: none; color: #35654f; font-size: 10px; font-weight: 650; }
.expand-icon { margin-left: auto; color: #698076; }
details[open] > summary .expand-icon { transform: rotate(180deg); }
.citation blockquote {
  margin: 0;
  padding: 10px 12px;
  border-top: 1px solid #ebefea;
  color: #4b6254;
  font-size: 12px;
  line-height: 1.75;
  overflow-wrap: anywhere;
}
.fold { border-top: 1px solid #edf0eb; padding: 12px 0; }
.fold > summary { margin: 0; }
.fold[open] > summary { margin-bottom: 10px; }
.draft { padding: 11px 12px; background: #f6f8f4; border-radius: 8px; color: #40584a; white-space: pre-wrap; overflow-wrap: anywhere; }
.validations, .tool-calls { padding: 0; margin: 0; list-style: none; }
.validations { display: grid; gap: 5px; color: #52695a; font-size: 12px; }
.validations li { display: flex; align-items: baseline; gap: 6px; }
.validations svg { color: #3d7958; transform: translateY(2px); }
.tool-calls { display: grid; gap: 7px; margin-top: 10px; }
.tool-calls li, .graph-details { padding: 8px 10px; border-radius: 7px; background: #f3f6f2; overflow-wrap: anywhere; }
.tool-calls strong, .graph-details strong { font-size: 12px; }
.tool-calls p, .graph-details p { color: #465e51; font-size: 12px; }
.tool-calls small, .graph-details code { color: #5b7365; font-size: 10px; }
.graph-details { margin-top: 8px; }
.graph-details ol { padding-left: 18px; margin: 5px 0 0; }
.analysis-pending { padding: 18px 20px; }
.analysis-pending p, .analysis-empty { color: #5b7063; font-size: 13px; }
.analysis-pending button { margin-top: 12px; }
@media (max-width: 530px) {
  .analysis-heading, .analysis-pending { padding: 14px; }
  .recommendation, .evidence { margin-left: 14px; margin-right: 14px; }
}
</style>
