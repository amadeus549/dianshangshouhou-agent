<script setup>
import { nextTick, ref } from 'vue'
import { BookOpen, ChevronDown, LoaderCircle, MessageCircle, Send } from 'lucide-vue-next'
import { api, stamp } from './data'

const props = defineProps({ ticketId: Number, writable: Boolean })
const turns = ref([])
const question = ref('')
const loading = ref(false)
const loaded = ref(false)
const sending = ref(false)
const error = ref('')
const log = ref(null)
const endpoint = () => `tickets/${props.ticketId}/policy-chat`

async function showLatest() {
  await nextTick()
  if (log.value) log.value.scrollTop = log.value.scrollHeight
}

async function loadHistory() {
  if (loading.value) return
  loading.value = true
  error.value = ''
  try {
    turns.value = await api(endpoint())
    loaded.value = true
    await showLatest()
  } catch (failure) {
    error.value = failure.message
  } finally {
    loading.value = false
  }
}

function onToggle(event) {
  if (event.currentTarget.open && !loaded.value) loadHistory()
}

async function ask() {
  const value = question.value.trim()
  if (!props.writable || !value || sending.value) return
  sending.value = true
  error.value = ''
  try {
    turns.value = await api(endpoint(), { question: value })
    question.value = ''
    await showLatest()
  } catch (failure) {
    error.value = failure.message
  } finally {
    sending.value = false
  }
}
</script>

<template>
  <details class="policy-chat" @toggle="onToggle">
    <summary class="policy-chat-heading">
      <span><MessageCircle :size="19" aria-hidden="true" />售后政策助手</span>
      <ChevronDown class="policy-toggle" :size="16" aria-hidden="true" />
    </summary>
    <div class="policy-chat-body" :aria-busy="loading || sending">
      <p v-if="loading" class="chat-status" role="status">正在读取对话…</p>
      <div v-if="turns.length" ref="log" class="policy-log" role="log" aria-label="政策问答记录" tabindex="0">
        <article v-for="turn in turns" :key="turn.id" class="policy-turn">
          <div class="policy-question">
            <small>{{ turn.author }} · {{ stamp(turn.created) }}</small>
            <p>{{ turn.question }}</p>
          </div>
          <div class="policy-answer">
            <div class="policy-answer-label"><strong>政策助手</strong><span>{{ turn.retrieval === 'BM25' ? '本地检索 · BM25' : 'AI 回答 · Milvus' }}</span></div>
            <p>{{ turn.answer }}</p>
            <details v-for="citation in turn.citations" :key="citation.id" class="policy-source">
              <summary><BookOpen :size="14" aria-hidden="true" /><code>{{ citation.id }}</code>{{ citation.title }}</summary>
              <blockquote>{{ citation.excerpt }}</blockquote>
            </details>
          </div>
        </article>
      </div>
      <p v-else-if="loaded" class="chat-status">{{ writable ? '可以查询政策条件、所需凭证，并在同一张工单里追问。' : '这张工单还没有政策问答。' }}</p>
      <p v-if="error" class="chat-error" role="alert">{{ error }}</p>
      <button v-if="error && !loaded" type="button" class="text-btn" @click="loadHistory">重新加载</button>
      <form v-if="writable && loaded" class="policy-form" @submit.prevent="ask">
        <label for="policy-question">政策问题</label>
        <textarea id="policy-question" v-model="question" rows="2" maxlength="500" :disabled="sending"
          placeholder="例如：质量换货需要哪些凭证？" />
        <button class="primary" :disabled="sending || !question.trim()">
          <component :is="sending ? LoaderCircle : Send" :class="{ spin: sending }" :size="15" aria-hidden="true" />
          {{ sending ? '正在查询…' : '发送问题' }}
        </button>
      </form>
    </div>
  </details>
</template>

<style scoped>
.policy-chat { min-width: 0; border: 1px solid #dce5dc; border-radius: 14px; background: #fff; }
.policy-chat-heading { display: flex; align-items: center; justify-content: space-between; gap: 8px; padding: 13px 16px; color: #294c3a; font-size: 14px; font-weight: 700; cursor: pointer; list-style: none; }
.policy-chat-heading::-webkit-details-marker { display: none; }
.policy-chat-heading > span, .policy-source summary { display: flex; align-items: center; gap: 7px; }
.policy-chat[open] > .policy-chat-heading { border-bottom: 1px solid #e7ede5; }
.policy-chat[open] .policy-toggle { transform: rotate(180deg); }
.policy-chat-body { padding: 13px 16px; }
.chat-status, .chat-error { margin: 0 0 10px; font-size: 12px; color: #4d6658; }
.chat-error { color: #913b36; }
.policy-log { display: grid; gap: 12px; max-height: 360px; overflow-y: auto; margin-bottom: 11px; padding: 0 3px 2px; }
.policy-turn { display: grid; gap: 6px; font-size: 12px; overflow-wrap: anywhere; }
.policy-question { justify-self: end; max-width: 90%; padding: 7px 10px; border-radius: 9px; background: #e7f2e9; color: #234c37; }
.policy-question small, .policy-answer-label span { color: #4c6456; font-size: 11px; }
.policy-question p, .policy-answer p { margin: 3px 0 0; white-space: pre-wrap; }
.policy-answer { padding: 9px 10px; border-radius: 9px; background: #f4f7f2; color: #344f40; }
.policy-answer-label { display: flex; flex-wrap: wrap; justify-content: space-between; gap: 4px 8px; }
.policy-source { margin-top: 6px; padding: 5px 7px; border: 1px solid #e0e9df; border-radius: 6px; background: #fff; }
.policy-source summary { cursor: pointer; }
.policy-source code { flex: none; color: #35654f; }
.policy-source blockquote { margin: 5px 0 0; color: #4d6254; white-space: pre-wrap; }
.policy-form { display: grid; gap: 6px; }
.policy-form label { color: #42604f; font-size: 12px; font-weight: 700; }
.policy-form textarea { width: 100%; resize: vertical; font-size: 12px; }
.policy-form button { justify-self: end; }
</style>
