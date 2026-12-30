<script setup>
import { ChevronRight, Flag, Ticket } from 'lucide-vue-next'
import { states, stamp, ticketNo } from './data'

defineProps({ rows: { type: Array, required: true }, compact: Boolean })
const emit = defineEmits(['open'])
</script>

<template>
  <div class="table-scroll ticket-list" :class="{ 'ticket-list--full': !compact }">
    <table aria-label="售后工单">
      <thead>
        <tr>
          <th scope="col">工单</th>
          <th scope="col" class="customer">客户与订单</th>
          <th scope="col" class="priority-col">优先级</th>
          <th scope="col">处理状态</th>
          <th scope="col" class="created-col">创建时间</th>
          <th scope="col"><span class="sr-only">打开工单</span></th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="t in rows" :key="t.id" @click="emit('open', t.id)">
          <td>
            <div class="ticket-subject">
              <span v-if="!compact" class="ticket-subject-icon" aria-hidden="true"><Ticket :size="17" /></span>
              <div>
                <button class="ticket-link" type="button" @click.stop="emit('open', t.id)">
                  {{ t.title }}
                </button>
                <div class="ticket-meta">
                  <span class="mono">{{ ticketNo(t.id) }}</span>
                  <span v-if="!compact" class="ticket-category">{{ t.category }}</span>
                  <span v-if="t.priority === 'HIGH'" class="priority mobile-priority">高优先级</span>
                </div>
              </div>
            </div>
          </td>
          <td class="customer">
            <span class="ticket-customer">{{ t.customer }}</span>
            <small class="mono">{{ t.orderId }}</small>
          </td>
          <td class="priority-col">
            <span class="priority" :class="t.priority">
              <Flag v-if="t.priority === 'HIGH'" :size="12" aria-hidden="true" />
              <i v-else></i>{{ t.priority === 'HIGH' ? '高优先级' : '普通' }}
            </span>
          </td>
          <td><span class="pill" :class="t.status">{{ states[t.status].name }}</span></td>
          <td class="time created-col"><time :datetime="t.created">{{ stamp(t.created) }}</time></td>
          <td class="row-arrow" aria-hidden="true"><ChevronRight :size="15" /></td>
        </tr>
      </tbody>
    </table>
  </div>
</template>

<style scoped>
.ticket-list--full td { padding-top: 15px; padding-bottom: 15px; }
.ticket-list--full th { padding-top: 12px; padding-bottom: 12px; }
.ticket-list tbody tr:focus-within { background: #f3f8f2; }
.ticket-subject { display: flex; align-items: center; gap: 11px; }
.ticket-subject-icon {
  display: grid;
  place-items: center;
  flex: none;
  width: 35px;
  height: 35px;
  border-radius: 9px;
  color: #4a7561;
  background: #edf4ee;
}
.ticket-link:hover { color: var(--green); }
.ticket-meta { display: flex; align-items: center; gap: 7px; margin-top: 3px; }
.ticket-category { font-size: 11px; color: #627568; }
.ticket-customer { font-weight: 600; }
.row-arrow { width: 36px; color: #7a8a7f; }
.mobile-priority { display: none; }
@media (max-width: 700px) {
  .ticket-list--full .ticket-subject-icon { display: none; }
  .ticket-list--full .created-col { display: none; }
}
@media (max-width: 520px) {
  .ticket-list--full table { table-layout: fixed; }
  .ticket-list--full th:first-child { width: auto; }
  .ticket-list--full th:nth-child(4) { width: 85px; }
  .ticket-list--full th:last-child { width: 24px; }
  .ticket-list--full .customer, .ticket-list--full .priority-col { display: none; }
  .ticket-list--full :is(.ticket-subject, .ticket-subject > div) { min-width: 0; width: 100%; }
  .ticket-list--full .ticket-link { width: 100%; max-width: none; }
  .ticket-list--full .ticket-meta { flex-wrap: wrap; gap: 3px 6px; white-space: normal; }
  .ticket-list--full .mobile-priority { display: inline-flex; color: #a45b28; font-size: 10px; }
  .ticket-list--full .row-arrow { width: 24px; padding: 0; }
}
</style>
