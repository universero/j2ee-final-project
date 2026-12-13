<script setup lang="ts">
import { computed, ref, onMounted, onBeforeUnmount } from 'vue'
import { ArrowUp, ChevronDown, Clock3, MapPin, PencilLine, RotateCcw } from 'lucide-vue-next'
import { accountRequest } from '@/services/account'

const root = ref<HTMLElement>()
function closeOutside(event: PointerEvent) {
  if (event.target instanceof Node && !root.value?.contains(event.target)) opened.value = false
}
onMounted(() => document.addEventListener('pointerdown', closeOutside))
onBeforeUnmount(() => document.removeEventListener('pointerdown', closeOutside))
function reset() {
  answers.value = Array<string>(5).fill('')
  choices.value = []
  custom.value = []
  input.value = ''
  items.value = []
  searched.value = false
  error.value = ''
}
const questions = [
  {
    title: '最近有什么想做、但还没找到机会开始的事吗？',
    options: [
      '想学点课堂以外的东西',
      '想找机会展示一下自己',
      '想认识一些志同道合的人',
      '想给学习生活换换节奏',
      '想做点对别人有帮助的事',
      '还没想法，想随便逛逛',
    ],
  },
  {
    title: '如果有机会参加一次，你会更想试试哪些？',
    options: [
      '听听行业前辈的经验',
      '动手做一个作品或项目',
      '和队友一起解决一道难题',
      '看演出或体验艺术创作',
      '运动一下、参加场比赛',
      '走出校园做实践',
      '参与志愿服务',
      '帮忙组织一场活动',
      '都愿意了解',
    ],
  },
  {
    title: '参加之后，你最希望自己多一份什么收获？',
    options: [
      '提升个人专业技能',
      '增加竞赛经历',
      '获得综合素质加分',
      '认识志同道合的人',
      '放松心情、调节状态',
      '先看看，有趣就参加',
      '拓展跨专业知识',
      '了解行业与职业方向',
      '获得动手实践机会',
      '找到竞赛队友',
      '完成一个作品或项目',
      '争取奖项或成果',
      '积累志愿服务时长',
      '获得实践证明或证书',
      '提升组织与沟通能力',
      '和朋友创造共同经历',
      '尝试以前没做过的事',
      '获得兼职收入',
      '积累工作经验',
    ],
  },
  {
    title: '什么样的参与方式，会让你更愿意迈出第一步？',
    options: [
      '一个人也能轻松参加',
      '能和朋友一起去',
      '有机会认识队友',
      '新手友好，有人带着做',
      '有一定挑战，能发挥已有能力',
      '先听听看看也很好',
      '都可以',
    ],
  },
  {
    title: '接下来哪段时间，你比较愿意留给自己参加活动？',
    options: ['今天或明天', '这周工作日', '这个周末', '未来两周', '暂时没定，先收藏感兴趣的'],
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
const answers = ref(Array<string>(5).fill('')),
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
const multi = computed(() => step.value >= 0 && step.value < 4)
const moreGoals = ref(false)
const visibleOptions = computed(() =>
  step.value === 2 && !moreGoals.value
    ? question.value?.options.slice(0, 6)
    : question.value?.options,
)
function skip() {
  if (step.value >= 0) answers.value[step.value] = '暂不确定'
  choices.value = []
  custom.value = []
  input.value = ''
}
function choose(option: string) {
  if (multi.value) {
    const any = ['还没想法，想随便逛逛', '都愿意了解', '先看看，有趣就参加', '都可以'][step.value]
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
    <Transition name="agent-pop">
      <div v-if="opened" class="agent-popover">
        <section class="chat" aria-label="AA活动助手">
          <header class="chat-header">
            <span class="mascot mini" aria-hidden="true">
              <img src="/images/ticket-body.webp" alt="" />
            </span>
            <span class="chat-title">
              <b>AA 活动助手</b>
              <small>回答几个问题，帮你挑活动</small>
            </span>
            <span class="chat-actions">
              <button
                type="button"
                aria-label="重新开始"
                title="重新开始"
                :disabled="busy"
                @click="reset"
              >
                <RotateCcw :size="16" aria-hidden="true" />
              </button>
<<<<<<< Updated upstream
              <button type="button" aria-label="收起对话框" title="收起" @click="opened = false">
                <ChevronDown :size="18" aria-hidden="true" />
              </button>
            </span>
          </header>
          <fieldset :disabled="busy">
            <div v-if="answers.some(Boolean)" class="chips chips-review">
              <template v-for="(a, i) in answers" :key="i">
                <button v-if="a" :aria-label="'修改偏好：' + a" @click="edit(i)">
                  {{ a }} <PencilLine :size="14" aria-hidden="true" />
=======
            </template>
          </div>
          <strong>{{ question?.title ?? '还想调整什么？也可以直接查看推荐。' }}</strong
          ><small v-if="multi">可多选</small>
          <div v-if="question" class="chips">
            <button
              v-for="o in visibleOptions"
              :key="o"
              :aria-pressed="choices.includes(o)"
              @click="choose(o)"
            >
              {{ o }}
            </button>
          </div>
          <div v-if="question" class="question-actions">
            <button v-if="step === 2" type="button" @click="moreGoals = !moreGoals">
              {{ moreGoals ? '收起收获' : '更多收获' }}
            </button>
            <button type="button" @click="skip">跳过这一题</button>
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
>>>>>>> Stashed changes
                </button>
              </template>
            </div>
            <p class="question">
              <strong>{{ question?.title ?? '还想调整什么？也可以直接查看推荐。' }}</strong>
              <small v-if="multi">可多选</small>
            </p>
            <div v-if="question" class="chips">
              <button
                v-for="o in question.options"
                :key="o"
                type="button"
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
          <p v-if="busy" role="status" class="status-note">
            AA正在整理你的偏好<span class="dots" aria-hidden="true"><i></i><i></i><i></i></span>
          </p>
          <p v-if="error" role="alert" class="status-note error">{{ error }}</p>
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
            <span class="result-meta">
              <Clock3 :size="14" aria-hidden="true" />
              {{ item.start.replace('T', ' ').slice(0, 16) }} 至
              {{ item.end.replace('T', ' ').slice(0, 16) }}
            </span>
            <span class="result-meta">
              <MapPin :size="14" aria-hidden="true" />{{ item.campus }} · {{ item.location }} ·
              {{ item.reason }}
            </span>
          </RouterLink>
        </section>
      </div>
    </Transition>
  </div>
</template>

<style scoped>
.ticket-agent {
  --mascot-width: 4rem;
  --launcher-ease: cubic-bezier(0.2, 0, 0, 1);
  position: relative;
  margin: 1rem auto 0;
  max-width: 46rem;
  color: var(--foreground);
}
.launcher {
  display: inline-grid;
  grid-template-columns: var(--mascot-width) 1fr;
  align-items: center;
  padding: 0.25rem 0.9rem 0.25rem 0.25rem;
  font-weight: 700;
  background: var(--surface);
  border: 1px solid var(--border);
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
  margin-top: 0.85rem;
  padding: 1rem 1.15rem 1.1rem;
  text-align: left;
  color: var(--foreground);
  border-radius: 1.25rem;
  background: var(--surface);
  border: 1px solid var(--border);
}
.chat-header {
  display: flex;
  align-items: center;
  gap: 0.6rem;
  padding-bottom: 0.7rem;
  border-bottom: 1px solid var(--border);
}
.mascot.mini {
  flex: 0 0 auto;
  width: 2.4rem;
}
.chat-title {
  display: grid;
  flex: 1;
  min-width: 0;
  line-height: 1.3;
}
.chat-title b {
  font-size: 0.95rem;
}
.chat-title small,
.question small {
  font-size: 0.72rem;
  color: var(--muted);
}
.chat-actions {
  display: flex;
  gap: 0.3rem;
}
.chat .chat-actions button {
  width: 1.9rem;
  height: 1.9rem;
  padding: 0;
  border-radius: 50%;
  background: transparent;
}
.chat .chat-actions button:hover:enabled {
  background: var(--surface-hover);
}
.question {
  display: flex;
  align-items: baseline;
  gap: 0.5rem;
  margin: 0.9rem 0 0;
  font-size: 0.95rem;
}
.question strong {
  font-weight: 700;
}
.chips {
  display: flex;
  flex-wrap: wrap;
  gap: 0.45rem;
  margin: 0.7rem 0;
}
.chat .chips button {
  font-size: 0.85rem;
  padding: 0.45rem 0.75rem;
  border: 1px solid var(--border);
  background: var(--surface-soft);
  transition:
    background-color 150ms ease,
    border-color 150ms ease,
    transform 150ms ease;
}
.chips button:hover:enabled {
  border-color: #d7bce9;
  transform: translateY(-1px);
}
.chat .chips-review button {
  border-color: transparent;
  background: var(--accent);
  color: var(--accent-ink);
}
form {
  display: flex;
  align-items: stretch;
  gap: 0.45rem;
  margin: 0.85rem 0 0;
}
.chat button,
.chat input {
  border: 1px solid transparent;
  border-radius: 999px;
  background: var(--surface-hover);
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
  background: var(--surface-hover);
}
.chat .chips button[aria-pressed='true'],
.chat .find,
.chat .send {
  background: var(--accent);
  color: var(--accent-ink);
}
.chat .chips button[aria-pressed='true']:hover:enabled {
  background: #dcbceb;
}
.chat .find:hover:enabled,
.chat .send:hover:enabled {
  background: #dcbceb;
  opacity: 1;
}
.chat button:focus-visible,
.chat input:focus-visible,
.results a:focus-visible {
  outline: 2px solid #b98fd4;
  outline-offset: 2px;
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
  padding: 0.4rem 0.7rem;
  border-radius: 1.25rem;
  background: var(--surface-soft);
  border: 1px solid var(--border);
}
.composer:focus-within {
  outline: none;
  border-color: #b98fd4;
  box-shadow: 0 0 0 3px rgb(185 143 212 / 22%);
}
.composer input {
  flex: 1 1 8rem;
  background: transparent;
  padding: 0.3rem 0.1rem;
  outline: none;
  border-color: transparent;
  font-size: 0.9rem;
}
.chat .tag,
.chat .tag:hover:enabled {
  background: var(--accent);
  color: var(--accent-ink);
  padding: 0.2rem 0.55rem;
  max-width: 100%;
  overflow-wrap: anywhere;
}
.chat .send {
  width: 2.9rem;
  padding: 0;
  border-radius: 1.25rem;
}
.chat .send:disabled {
  opacity: 0.45;
  cursor: default;
}
.chat .find {
  width: 100%;
  margin-top: 0.7rem;
  padding: 0.68rem 1rem;
  font-weight: 700;
  border-radius: 1.25rem;
  transition:
    background-color 150ms ease,
    transform 150ms ease,
    box-shadow 150ms ease;
}
.chat .find:hover:enabled {
  transform: translateY(-1px);
  box-shadow: 0 6px 16px rgb(227 206 241 / 55%);
}
.status-note {
  margin: 0.8rem 0 0;
  font-size: 0.85rem;
  color: var(--muted);
}
.status-note.error {
  font-weight: 600;
  color: var(--danger-text);
}
.dots {
  display: inline-flex;
  gap: 3px;
  margin-left: 0.35rem;
}
.dots i {
  width: 4px;
  height: 4px;
  border-radius: 50%;
  background: currentColor;
  animation: blink 1.2s infinite;
}
.dots i:nth-child(2) {
  animation-delay: 0.2s;
}
.dots i:nth-child(3) {
  animation-delay: 0.4s;
}
@keyframes blink {
  0%,
  60%,
  100% {
    opacity: 0.25;
  }
  30% {
    opacity: 1;
  }
}
.results {
  margin-top: 0.85rem;
}
.results > strong {
  display: block;
  font-size: 0.92rem;
}
.results p {
  margin: 0.5rem 0 0.2rem;
  font-size: 0.85rem;
}
.results a {
  display: grid;
  gap: 0.3rem;
  margin-top: 0.5rem;
  padding: 0.65rem 0.8rem;
  border-radius: 0.9rem;
  background: var(--surface-soft);
  transition:
    background-color 150ms ease,
    transform 150ms ease;
}
.results a:hover {
  background: var(--surface-hover);
  transform: translateX(2px);
}
.results b {
  font-size: 0.92rem;
}
.result-meta {
  display: flex;
  align-items: center;
  gap: 0.35rem;
  font-size: 0.8rem;
  color: var(--muted);
}
.result-meta svg {
  flex: none;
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
  .agent-pop-enter-active,
  .agent-pop-leave-active {
    transition: none;
  }
  .chips button,
  .chat .find,
  .results a {
    transition: none;
  }
  .dots i {
    animation: none;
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
  width: min(26rem, calc(100vw - var(--app-sidebar-width) - 4rem));
  z-index: 30;
  max-height: min(34rem, 72svh);
  overflow-y: auto;
  overscroll-behavior: contain;
  scrollbar-width: thin;
  transform-origin: top right;
  border-radius: 1.25rem;
  box-shadow: 0 14px 44px rgb(15 10 28 / 22%);
}
.agent-pop-enter-active {
  transition:
    opacity 220ms cubic-bezier(0.2, 0, 0, 1),
    transform 220ms cubic-bezier(0.2, 0, 0, 1);
}
.agent-pop-leave-active {
  transition:
    opacity 160ms ease,
    transform 160ms ease;
}
.agent-pop-enter-from,
.agent-pop-leave-to {
  opacity: 0;
  transform: translateY(-0.4rem) scale(0.97);
}
.chat {
  margin-top: 0;
}
.results {
  margin-top: 0.85rem;
}
@media (max-width: 900px) {
  .agent-popover {
    width: 100%;
  }
}
</style>
