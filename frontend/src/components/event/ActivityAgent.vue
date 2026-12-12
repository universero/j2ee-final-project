<script setup lang="ts">
import { computed, ref, onMounted, onBeforeUnmount } from 'vue'
import { ArrowUp, PencilLine } from 'lucide-vue-next'
import { accountRequest } from '@/services/account'

const root = ref<HTMLElement>()
function closeOutside(event: PointerEvent) {
  if (event.target instanceof Node && !root.value?.contains(event.target)) opened.value = false
}
onMounted(() => document.addEventListener('pointerdown', closeOutside))
onBeforeUnmount(() => document.removeEventListener('pointerdown', closeOutside))
function reset() {
  answers.value = ['', '', '', '']
  choices.value = []
  custom.value = []
  input.value = ''
  items.value = []
  searched.value = false
  error.value = ''
}
const questions = [
  {
    title: '这次想看看哪类校园活动？',
    options: ['交流体验', '竞赛', '实践服务', '校内兼职', '都看看'],
  },
  { title: '你哪段时间方便参加？', options: ['今天', '明天', '本周末', '未来七天', '时间灵活'] },
  {
    title: '一场活动最多想花多久？',
    options: ['最多30分钟', '最多1小时', '最多2小时', '空档内都可以'],
  },
  {
    title: '这次参加活动，希望有什么收获？',
    options: [
      '学点知识',
      '认识新朋友',
      '放松一下',
      '积累实践经历',
      '挑战自己',
      '赚点零花钱',
      '没想好',
    ],
  },
]
interface Hit {
  id: number
  title: string
  campus: string
  location: string
  start: string
  end: string
  reason: string
}
const opened = ref(false),
  busy = ref(false),
  searched = ref(false)
const answers = ref(['', '', '', '']),
  input = ref(''),
  error = ref(''),
  choices = ref<string[]>([])
const custom = ref<string[]>([])
const tags = computed(() => [...choices.value, ...custom.value])
const canSend = computed(() => Boolean(tags.value.length || input.value.trim()))
function commitText() {
  const value = input.value.trim()
  if (value && !tags.value.includes(value)) custom.value.push(value)
  input.value = ''
}
function removeTag(tag: string) {
  choices.value = choices.value.filter((v) => v !== tag)
  custom.value = custom.value.filter((v) => v !== tag)
}
const step = computed(() => answers.value.findIndex((a) => !a))
const question = computed(() => questions[step.value])
const items = ref<Hit[]>([])
const multi = computed(() => step.value === 0 || step.value === 3)
function choose(option: string) {
  if (multi.value) {
    const any = step.value === 0 ? '都看看' : '没想好'
    if (option === any) choices.value = choices.value.includes(any) ? [] : [any]
    else
      choices.value = choices.value.includes(option)
        ? choices.value.filter((v) => v !== option)
        : [...choices.value.filter((v) => v !== any), option]
    return
  }
  choices.value = choices.value.includes(option) ? [] : [option]
}
async function send(search: boolean) {
  commitText()
  if (!search && !canSend.value) return
  if (!search && !custom.value.length && step.value >= 0) {
    answers.value[step.value] = choices.value.join(' · ')
    choices.value = []
    searched.value = false
    error.value = ''
    return
  }
  busy.value = true
  error.value = ''
  try {
    const result = await accountRequest<{ answers: string[]; items: Hit[] }>(
      '/activity-agent',
      'POST',
      {
        answers: answers.value.map((v, i) =>
          i === step.value && choices.value.length ? choices.value.join(' · ') : v,
        ),
        input: custom.value.join(' · '),
        step: Math.max(0, step.value),
        search,
      },
    )
    answers.value = result.answers
    custom.value = []
    choices.value = []
    items.value = result.items
    searched.value = search
    input.value = ''
  } catch (e) {
    error.value = e instanceof Error ? e.message : '请求失败，请重试。'
  } finally {
    busy.value = false
  }
}
function edit(i: number) {
  commitText()
  if (step.value >= 0 && tags.value.length) answers.value[step.value] = tags.value.join(' · ')
  const previous = answers.value[i] ?? ''
  answers.value[i] = ''
  const values = previous.split(/\s*·\s*|、/).filter(Boolean)
  choices.value = values.filter((v) => questions[i]?.options.includes(v))
  custom.value = values.filter((v) => !choices.value.includes(v))
  searched.value = false
  error.value = ''
}
</script>

<template>
  <div ref="root" class="ticket-agent" :class="{ 'is-open': opened }" @keydown.esc="opened = false">
    <button class="launcher" :aria-expanded="opened" @click="opened = !opened">
      <span class="mascot" :class="{ fold: opened, walk: busy }" aria-hidden="true">
        <img class="leg left" src="/images/ticket-leg-0.webp" alt="" />
        <img class="leg right" src="/images/ticket-leg-1.webp" alt="" />
        <img src="/images/ticket-body.webp" alt="" />
      </span>
      <span class="label">AA · 帮我找活动</span>
    </button>
    <div v-if="opened" class="agent-popover">
      <section class="chat" aria-label="AA活动助手">
        <fieldset :disabled="busy">
          <div class="chat-actions">
            <button type="button" @click="reset">重新开始</button>
            <button type="button" @click="opened = false" aria-label="收起对话框">收起</button>
          </div>
          <div v-if="answers.some(Boolean)" class="chips">
            <template v-for="(a, i) in answers" :key="i">
              <button v-if="a" :aria-label="'修改偏好：' + a" @click="edit(i)">
                {{ a }} <PencilLine :size="15" aria-hidden="true" />
              </button>
            </template>
          </div>
          <strong>{{ question?.title ?? '还想调整什么？也可以直接查看推荐。' }}</strong
          ><small v-if="multi">可多选</small>
          <div v-if="question" class="chips">
            <button
              v-for="o in question.options"
              :key="o"
              :aria-pressed="choices.includes(o)"
              @click="choose(o)"
            >
              {{ o }}
            </button>
          </div>
          <form @submit.prevent="send(false)">
            <div class="composer">
              <template v-for="(tag, index) in tags" :key="tag">
                <span v-if="index" aria-hidden="true">·</span>
                <button
                  type="button"
                  class="tag"
                  :aria-label="'移除标签：' + tag"
                  @click="removeTag(tag)"
                >
                  {{ tag }}
                </button>
              </template>
              <span v-if="tags.length && input.trim()" aria-hidden="true">·</span>
              <input
                v-model="input"
                @blur="commitText"
                maxlength="300"
                aria-label="告诉AA你的偏好"
                placeholder="也可以自己说说想法…"
              />
            </div>
            <button class="send" aria-label="发送" :disabled="!canSend">
              <ArrowUp :size="20" aria-hidden="true" />
            </button>
          </form>
          <button v-if="answers.some(Boolean) || canSend" class="find" @click="send(true)">
            查看我的专属推荐
          </button>
        </fieldset>
        <p v-if="busy" role="status">AA正在整理你的偏好…</p>
        <p v-if="error" role="alert">{{ error }}</p>
      </section>
      <section v-if="opened && searched" class="results" aria-label="专属推荐" tabindex="0">
        <strong>我的专属推荐 · {{ items.length }} 场</strong>
        <p v-if="!items.length">暂时没有符合条件且可报名的活动，可以调整上面的时间或校区。</p>
        <RouterLink
          v-for="item in items"
          :key="item.id"
          :to="{ name: 'activity-detail', params: { id: item.id } }"
        >
          <b>{{ item.title }}</b>
          <span
            >{{ item.start.replace('T', ' ').slice(0, 16) }} 至
            {{ item.end.replace('T', ' ').slice(0, 16) }}</span
          >
          <span>{{ item.campus }} · {{ item.location }} · {{ item.reason }}</span>
        </RouterLink>
      </section>
    </div>
  </div>
</template>

<style scoped>
.ticket-agent {
  --mascot-width: 4rem;
  --launcher-ease: cubic-bezier(0.2, 0, 0, 1);
  position: relative;
  margin: 1rem auto 0;
  max-width: 46rem;
  color: #401c35;
}
.launcher {
  display: inline-grid;
  grid-template-columns: var(--mascot-width) 1fr;
  align-items: center;
  padding: 0.25rem 0.9rem 0.25rem 0.25rem;
  font-weight: 700;
  background: #fff7fc;
  border: 1px solid #eac9e1;
  border-radius: 2rem;
}
.mascot {
  display: inline-block;
  position: relative;
  width: var(--mascot-width);
  aspect-ratio: 1.5;
  transform-origin: 50% 80%;
}
.label {
  min-width: 0;
  overflow: hidden;
  white-space: nowrap;
}
/* 桌面端默认收起，只露出吉祥物；悬停、键盘聚焦或面板打开时再向右展开出文字 */
@media (hover: hover) and (min-width: 901px) {
  .launcher {
    grid-template-columns: var(--mascot-width) 0fr;
    padding-right: 0.25rem;
    transition:
      grid-template-columns 0.28s var(--launcher-ease),
      padding 0.28s var(--launcher-ease);
  }
  .label {
    opacity: 0;
    transition: opacity 0.12s ease;
  }
  .ticket-agent:is(:hover, .is-open, :has(:focus-visible)) .launcher {
    grid-template-columns: var(--mascot-width) 1fr;
    padding-right: 0.9rem;
    transition-duration: 0.45s;
  }
  .ticket-agent:is(:hover, .is-open, :has(:focus-visible)) .label {
    opacity: 1;
    transition: opacity 0.4s var(--launcher-ease) 0.08s;
  }
}
.mascot img {
  position: absolute;
  inset: 0;
  width: 100%;
}
.leg {
  transition: transform 0.35s;
  transform-origin: 50% 75%;
}
.fold .leg {
  transform: translateY(-14%) scaleY(0.12);
}
.launcher:hover .mascot:not(.walk) {
  animation: nod 0.6s ease;
}
.walk {
  animation: stride 0.65s ease-in-out infinite alternate;
}
.walk .leg {
  animation: step 0.42s ease-in-out infinite alternate;
}
.walk .right {
  animation-direction: alternate-reverse;
}
@keyframes nod {
  50% {
    transform: rotate(-9deg);
  }
}
@keyframes stride {
  to {
    transform: translateX(3px);
  }
}
@keyframes step {
  from {
    transform: translateY(0);
  }
  to {
    transform: translate(3%, -7%);
  }
}
.chat,
.results {
  position: relative;
  isolation: isolate;
  margin-top: 1rem;
  padding: 1rem 1.25rem;
  text-align: left;
  color: var(--foreground);
  --panel: color-mix(in srgb, var(--surface) 60%, transparent);
}
:global([data-theme='light']) .chat,
:global([data-theme='light']) .results {
  --panel: rgb(170 161 181 / 60%);
}
.chat::before,
.results::before {
  content: '';
  position: absolute;
  inset: 0;
  z-index: -1;
  pointer-events: none;
  border-radius: 1.6rem;
  background: var(--panel);
  filter: blur(5px);
}
.chips,
form {
  display: flex;
  flex-wrap: wrap;
  gap: 0.5rem;
  margin: 0.8rem 0;
}
.chat button,
.chat input {
  border: 0;
  border-radius: 999px;
  background: color-mix(in srgb, var(--foreground) 12%, transparent);
  color: inherit;
}
.chat button {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  gap: 0.45rem;
  padding: 0.55rem 0.95rem;
  cursor: pointer;
}
.chat button:hover:enabled {
  background: color-mix(in srgb, var(--foreground) 24%, transparent);
}
.chat button[aria-pressed='true'],
.chat .find,
.chat .send {
  background: #e3cef1;
  color: #41294c;
}
.chat button[aria-pressed='true']:hover:enabled,
.chat .find:hover:enabled,
.chat .send:hover:enabled {
  background: #e3cef1;
  opacity: 0.9;
}
.chat small {
  margin-inline-start: 0.6rem;
}
.chat input {
  min-width: 0;
  flex: 1;
  padding: 0.6rem 1rem;
}
.composer {
  flex: 1;
  min-width: 0;
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 0.35rem;
  padding: 0.35rem 0.65rem;
  border-radius: 1.25rem;
  background: color-mix(in srgb, var(--foreground) 12%, transparent);
}
.composer:focus-within {
  outline: 2px solid #d7bce9;
}
.composer input {
  flex: 1 1 9rem;
  background: transparent;
  padding: 0.3rem;
  outline: none;
}
.chat .tag,
.chat .tag:hover:enabled {
  background: #e3cef1;
  color: #41294c;
  padding: 0.2rem 0.55rem;
  max-width: 100%;
  overflow-wrap: anywhere;
}
.chat .send {
  width: 2.65rem;
  height: 2.65rem;
  padding: 0;
}
.chat .send:disabled {
  opacity: 0.45;
  cursor: default;
}
.results {
  max-height: 19rem;
  overflow: auto;
}
.results a {
  display: grid;
  gap: 0.25rem;
  padding: 0.65rem 0;
  border-top: 1px solid #eac9e1;
}
.results span {
  font-size: 0.85rem;
}
@media (prefers-reduced-motion: reduce) {
  .mascot,
  .mascot .leg {
    animation: none !important;
    transition: none;
  }
  .launcher,
  .label {
    transition: none;
  }
}
</style>

<style scoped>
.ticket-agent {
  position: relative;
}
.agent-popover {
  position: absolute;
  top: calc(100% + 0.65rem);
  right: 0;
  width: min(46rem, calc(100vw - var(--app-sidebar-width) - 5rem));
  z-index: 30;
  max-height: min(36rem, 70svh);
  overflow-y: auto;
  overscroll-behavior: contain;
  border-radius: 1.6rem;
  backdrop-filter: blur(8px);
  box-shadow: 0 12px 40px rgb(40 20 45 / 12%);
}
.chat {
  margin-top: 0;
}
.results {
  margin-top: 0.5rem;
  max-height: none;
}
.chat-actions {
  display: flex;
  justify-content: flex-end;
  gap: 0.5rem;
  margin-bottom: 0.6rem;
}
.chat-actions button {
  padding: 0.25rem 0.65rem;
  font-size: 0.8rem;
}
@media (max-width: 900px) {
  .agent-popover {
    width: 100%;
  }
}
</style>
