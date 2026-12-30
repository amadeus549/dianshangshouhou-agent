<script setup>
import { computed, ref } from 'vue'
import { ChevronDown, Activity } from 'lucide-vue-next'
import { dayKey } from './data'
const props = defineProps({ tickets: Array })
const days = ref(7),
  hover = ref(-1)
const points = computed(() => {
  return Array.from({ length: Number(days.value) }, (_, i) => {
    const d = new Date()
    d.setDate(d.getDate() - Number(days.value) + 1 + i)
    const key = dayKey(d)
    return {
      label: key.slice(5).replace('-', '/'),
      opened: props.tickets.filter((t) => t.created.startsWith(key)).length,
      resolved: props.tickets.filter(
        (t) =>
          ['DONE', 'REJECTED'].includes(t.status) && t.updated.startsWith(key),
      ).length,
    }
  })
})
const maximum = computed(() =>
  Math.max(
    4,
    Math.ceil(
      Math.max(...points.value.map((p) => Math.max(p.opened, p.resolved))) / 4,
    ) * 4,
  ),
)
const x = (i) => 34 + (i * 534) / (Number(days.value) - 1)
const y = (n) => 138 - (n / maximum.value) * 122
function line(field) {
  return points.value.reduce((path, p, i) => {
    if (!i) return 'M ' + x(i) + ' ' + y(p[field])
    const middle = (x(i - 1) + x(i)) / 2
    return (
      path +
      ' C ' +
      middle +
      ' ' +
      y(points.value[i - 1][field]) +
      ' ' +
      middle +
      ' ' +
      y(p[field]) +
      ' ' +
      x(i) +
      ' ' +
      y(p[field])
    )
  }, '')
}
</script>
<template>
  <section class="panel trend">
    <div class="panel-head">
      <h2><Activity :size="17" />工单趋势</h2>
      <label class="range"
        ><select v-model="days" @change="hover = -1" aria-label="趋势时间范围">
          <option :value="7">近 7 天</option>
          <option :value="14">近 14 天</option></select
        ><ChevronDown :size="12"
      /></label>
    </div>
    <div class="legend">
      <span><i class="line-key"></i>新增工单</span
      ><span><i class="line-key dashed"></i>已办结</span
      ><span v-if="hover >= 0" class="peek"
        >{{ points[hover].label }} · 新增 {{ points[hover].opened }} / 办结
        {{ points[hover].resolved }}</span
      >
    </div>
    <svg
      class="plot"
      viewBox="0 0 591 167"
      preserveAspectRatio="none"
      role="img"
      :aria-label="'近 ' + days + ' 天工单数量趋势'"
    >
      <defs>
        <linearGradient id="area" x1="0" y1="0" x2="0" y2="1">
          <stop stop-color="#67b997" stop-opacity=".3" />
          <stop offset="1" stop-color="#8cd1b3" stop-opacity=".025" />
        </linearGradient>
      </defs>
      <g v-for="n in 5" :key="n">
        <line
          x1="34"
          x2="568"
          :y1="y(((n - 1) * maximum) / 4)"
          :y2="y(((n - 1) * maximum) / 4)"
          stroke="#e7ebe5"
          stroke-dasharray="3 4"
        />
        <text x="14" :y="y(((n - 1) * maximum) / 4) + 4">
          {{ ((n - 1) * maximum) / 4 }}
        </text>
      </g>
      <path :d="line('opened') + ' L 568 138 L 34 138 Z'" fill="url(#area)" />
      <path
        :d="line('opened')"
        fill="none"
        stroke="#338364"
        stroke-width="2.7"
      />
      <path
        :d="line('resolved')"
        fill="none"
        stroke="#dba85d"
        stroke-width="2.1"
        stroke-dasharray="5 4"
      />
      <g
        v-for="(p, i) in points"
        :key="p.label"
        @mouseenter="hover = i"
        @mouseleave="hover = -1"
      >
        <circle
          :cx="x(i)"
          :cy="y(p.opened)"
          :r="hover === i ? 4.5 : 2.8"
          fill="#fff"
          stroke="#338364"
          stroke-width="2"
        />
        <text
          v-if="days === 7 || i % 2 === 0 || i === 13"
          :x="x(i)"
          y="159"
          text-anchor="middle"
        >
          {{ p.label }}
        </text>
        <rect :x="x(i) - 15" y="2" width="30" height="140" fill="transparent">
          <title>
            {{ p.label }}：新增 {{ p.opened }}，办结 {{ p.resolved }}
          </title>
        </rect>
      </g>
    </svg>
  </section>
</template>
