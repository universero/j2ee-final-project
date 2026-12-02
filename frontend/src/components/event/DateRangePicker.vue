<script setup lang="ts">
import { computed, nextTick, onMounted, onUnmounted, ref } from 'vue'
import { CalendarDays, ChevronLeft, ChevronRight, Clock3, X } from 'lucide-vue-next'
const props = defineProps<{
  label: string
  start: string
  end: string
  error?: string
  disabled?: boolean
}>()
const emit = defineEmits<{ change: [start: string, end: string] }>()
const root = ref<HTMLElement | null>(null)
const panel = ref<HTMLElement | null>(null)
const trigger = ref<HTMLButtonElement | null>(null)
const open = ref(false)
const active = ref<'start' | 'end'>('start')
const startDate = ref('')
const endDate = ref('')
const startTime = ref('09:00')
const endTime = ref('18:00')
const message = ref('')
const year = ref(2026)
const month = ref(0)
const pad = (n: number) => String(n).padStart(2, '0')
const today = new Intl.DateTimeFormat('sv-SE', {
  timeZone: 'Asia/Shanghai',
  year: 'numeric',
  month: '2-digit',
  day: '2-digit',
}).format(new Date())
const cells = computed(() => {
  const offset = new Date(year.value, month.value, 1).getDay()
  return Array.from({ length: 42 }, (_, i) => {
    const d = new Date(year.value, month.value, 1 - offset + i)
    return {
      key: `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`,
      day: d.getDate(),
      current: d.getMonth() === month.value,
    }
  })
})
function summary(value: string) {
  return value ? value.replace('T', ' ').replace(/-/g, ' / ') : '未设置'
}
async function show() {
  if (props.disabled) return
  startDate.value = props.start.slice(0, 10)
  endDate.value = props.end.slice(0, 10)
  startTime.value = props.start.slice(11, 16) || '09:00'
  endTime.value = props.end.slice(11, 16) || '18:00'
  const d = (startDate.value || today).split('-').map(Number)
  year.value = d[0]!
  month.value = d[1]! - 1
  active.value = 'start'
  message.value = ''
  open.value = true
  await nextTick()
  panel.value?.focus()
}
function close() {
  open.value = false
  trigger.value?.focus()
}
function move(n: number) {
  const d = new Date(year.value, month.value + n, 1)
  year.value = d.getFullYear()
  month.value = d.getMonth()
}
function select(key: string) {
  if (active.value === 'start') {
    startDate.value = key
    active.value = 'end'
  } else endDate.value = key
  message.value = ''
}
function apply() {
  if (!startDate.value || !endDate.value) {
    message.value = '请选择开始和结束日期'
    return
  }
  const start = `${startDate.value}T${startTime.value}`
  const end = `${endDate.value}T${endTime.value}`
  if (!startTime.value || !endTime.value || start >= end) {
    message.value = '结束时间必须晚于开始时间'
    return
  }
  emit('change', start, end)
  close()
}
function outside(e: PointerEvent) {
  if (open.value && !root.value?.contains(e.target as Node)) open.value = false
}
onMounted(() => document.addEventListener('pointerdown', outside))
onUnmounted(() => document.removeEventListener('pointerdown', outside))
</script>
<template>
  <div ref="root" class="range-picker" @keydown.esc.stop.prevent="close">
    <button
      ref="trigger"
      type="button"
      class="range-trigger"
      :disabled="disabled"
      :aria-expanded="open"
      @click="open ? close() : show()"
    >
      <CalendarDays :size="21" /><span
        ><strong>{{ label }}</strong
        ><small>{{ start ? `${summary(start)} → ${summary(end)}` : `设置${label}…` }}</small></span
      ><span class="range-plus">{{ open ? '−' : '+' }}</span>
    </button>
    <p v-if="error" class="range-error">{{ error }}</p>
    <div
      v-if="open"
      ref="panel"
      tabindex="-1"
      class="calendar-popover"
      role="group"
      :aria-label="`${label}日期选择器`"
    >
      <div class="endpoint-tabs">
        <button
          type="button"
          :class="{ active: active === 'start' }"
          :aria-pressed="active === 'start'"
          @click="active = 'start'"
        >
          <small>开始日期</small><strong>{{ startDate || '选择日期' }}</strong></button
        ><span>→</span
        ><button
          type="button"
          :class="{ active: active === 'end' }"
          :aria-pressed="active === 'end'"
          @click="active = 'end'"
        >
          <small>结束日期</small><strong>{{ endDate || '选择日期' }}</strong></button
        ><button type="button" class="close-calendar" aria-label="关闭日期选择器" @click="close">
          <X :size="17" />
        </button>
      </div>
      <div class="calendar-heading">
        <strong>{{ year }} 年 {{ month + 1 }} 月</strong
        ><button type="button" aria-label="上个月" @click="move(-1)">
          <ChevronLeft :size="22" /></button
        ><button type="button" aria-label="下个月" @click="move(1)">
          <ChevronRight :size="22" />
        </button>
      </div>
      <div class="calendar-week">
        <span v-for="day in ['日', '一', '二', '三', '四', '五', '六']" :key="day">{{ day }}</span>
      </div>
      <div class="calendar-days">
        <button
          v-for="cell in cells"
          :key="cell.key"
          type="button"
          :aria-label="cell.key"
          :aria-pressed="cell.key === startDate || cell.key === endDate"
          :aria-current="cell.key === today ? 'date' : undefined"
          :class="{
            muted: !cell.current,
            selected: cell.key === startDate || cell.key === endDate,
            between: startDate && endDate && cell.key > startDate && cell.key < endDate,
            today: cell.key === today,
          }"
          @click="select(cell.key)"
        >
          {{ cell.day }}
        </button>
      </div>
      <div class="calendar-times">
        <Clock3 :size="18" /><label
          >开始时间<input
            v-model="startTime"
            type="time"
            :aria-label="`${label}开始时刻`"
            required /></label
        ><span>→</span
        ><label
          >结束时间<input v-model="endTime" type="time" :aria-label="`${label}结束时刻`" required
        /></label>
      </div>
      <p v-if="message" role="alert" class="range-error">{{ message }}</p>
      <footer>
        <span>北京时间 · GMT+8</span><button type="button" @click="close">取消</button
        ><button type="button" class="confirm" @click="apply">确定</button>
      </footer>
    </div>
  </div>
</template>
<style scoped>
.range-picker {
  position: relative;
  margin-top: 12px;
}
.range-trigger {
  display: flex;
  align-items: center;
  gap: 14px;
  width: 100%;
  padding: 22px 18px;
  border: 1px solid var(--border);
  border-radius: 10px;
  text-align: left;
  background: var(--surface);
  color: var(--foreground);
  cursor: pointer;
}
.range-trigger:hover {
  background: var(--surface-hover);
}
.range-trigger strong {
  font-size: 19px;
  font-weight: 500;
}
.range-trigger small {
  display: block;
  font-size: 11px;
  color: var(--muted);
  margin-top: 7px;
  line-height: 1.7;
}
.range-plus {
  margin-left: auto;
  font-size: 24px;
}
.calendar-popover {
  position: relative;
  z-index: 2;
  margin-top: 8px;
  padding: 20px;
  background: var(--surface);
  border: 1px solid var(--border);
  border-radius: 12px;
  box-shadow: 0 12px 40px #20152a15;
  color: var(--foreground);
  outline: none;
}
.endpoint-tabs {
  display: flex;
  align-items: center;
  gap: 8px;
  border: 1px solid #e6e4e8;
  border-radius: 10px;
  padding: 6px;
}
.endpoint-tabs > button:not(.close-calendar) {
  flex: 1;
  padding: 13px 6px;
  border-radius: 7px;
  cursor: pointer;
}
.endpoint-tabs small {
  display: block;
  color: var(--muted);
  font-size: 10px;
}
.endpoint-tabs strong {
  font-size: 12px;
}
.endpoint-tabs .active {
  background: var(--surface-soft);
}
.close-calendar {
  padding: 4px;
  cursor: pointer;
}
.calendar-heading {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 25px 0 20px;
}
.calendar-heading strong {
  margin-right: auto;
  font-size: 19px;
}
.calendar-heading button {
  cursor: pointer;
}
.calendar-week,
.calendar-days {
  display: grid;
  grid-template-columns: repeat(7, 1fr);
  text-align: center;
  gap: 4px;
}
.calendar-week {
  font-size: 11px;
  color: var(--muted);
  margin-bottom: 10px;
}
.calendar-days button {
  position: relative;
  min-height: 38px;
  border-radius: 6px;
  font-size: 14px;
  cursor: pointer;
}
.calendar-days button:hover {
  background: var(--surface-hover);
}
.calendar-days .muted {
  color: var(--muted);
}
.calendar-days .between {
  background: var(--surface-hover);
}
.calendar-days .selected {
  background: var(--accent);
  color: var(--accent-ink);
}
.today:after {
  content: '';
  position: absolute;
  bottom: 3px;
  left: calc(50% - 2px);
  width: 4px;
  height: 4px;
  background: currentColor;
  border-radius: 100%;
}
.calendar-times {
  display: flex;
  align-items: center;
  gap: 12px;
  border-top: 1px solid #eee;
  margin-top: 20px;
  padding-top: 20px;
}
.calendar-times label {
  flex: 1;
  font-size: 10px;
  color: var(--muted);
}
.calendar-times input {
  width: 100%;
  display: block;
  color-scheme: light;
  background: var(--surface-soft);
  border: 0;
  border-radius: 6px;
  padding: 9px 4px;
  color: var(--foreground);
  font-size: 12px;
  margin-top: 5px;
}
footer {
  display: flex;
  align-items: center;
  gap: 15px;
  margin-top: 20px;
  padding-top: 16px;
  border-top: 1px solid #eee;
  font-size: 11px;
}
footer span {
  margin-right: auto;
  color: var(--muted);
}
footer button {
  cursor: pointer;
}
footer .confirm {
  padding: 9px 17px;
  background: var(--accent);
  color: var(--accent-ink);
  border-radius: 7px;
}
.range-error {
  color: var(--danger-text);
  font-size: 11px;
  margin-top: 8px;
}
button:focus-visible {
  outline: 2px solid #8c72b4;
  outline-offset: 2px;
}
@media (max-width: 400px) {
  .calendar-popover {
    padding: 12px;
  }
  .calendar-times {
    gap: 6px;
  }
  .range-trigger {
    padding: 17px 12px;
  }
}
</style>
