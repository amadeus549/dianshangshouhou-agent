<script setup>
import { useId } from 'vue'

const inkId = useId()

// An isometric acoustic wave surface, drawn as a family of continuous contour lines.
function ridge(x, z) {
  return (
    47 * Math.sin(x * 0.013 + z * 0.065) + 18 * Math.cos(x * 0.02 - z * 0.045)
  )
}
const lines = Array.from({ length: 70 }, (_, i) => {
  const z = i - 35
  return Array.from({ length: 91 }, (_, j) => {
    const x = j * 5
    return (
      (j ? 'L' : 'M') +
      (x + z * 1.38).toFixed(1) +
      ' ' +
      (97 + z * 1.8 + ridge(x, z)).toFixed(1)
    )
  }).join(' ')
})
</script>
<template>
  <svg
    class="wave-art"
    viewBox="-60 -20 570 260"
    preserveAspectRatio="xMidYMid slice"
    aria-hidden="true"
  >
    <defs>
      <linearGradient :id="inkId" x1="0%" y1="90%" x2="100%" y2="0%">
        <stop stop-color="#4ba77e" stop-opacity=".20" />
        <stop offset=".43" stop-color="#93cd96" />
        <stop offset=".68" stop-color="#d5f2a3" />
        <stop offset="1" stop-color="#6aa784" stop-opacity=".36" />
      </linearGradient>
    </defs>
    <g fill="none" :stroke="'url(#' + inkId + ')'" stroke-width=".95">
      <path v-for="(line, i) in lines" :key="i" :d="line" />
    </g>
  </svg>
</template>
