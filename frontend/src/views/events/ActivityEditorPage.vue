<script setup lang="ts">
import { computed, onMounted, onUnmounted, reactive, ref } from 'vue'
import { onBeforeRouteLeave, useRoute, useRouter } from 'vue-router'
import {
  ArrowLeft,
  ArrowUpRight,
  ImagePlus,
  MapPin,
  Building2,
  Users,
  LoaderCircle,
  Save,
} from 'lucide-vue-next'
import { activityCategories } from '@/constants/activityCategories'
import {
  activityDemoMode,
  emptyActivityForm,
  getOwnedActivity,
  saveOwnedActivity,
  type ActivityForm,
} from '@/services/myActivities'
import DateRangePicker from '@/components/event/DateRangePicker.vue'
import { activityFonts, activityTitleFont } from '@/constants/activityFonts'
import { ApiError } from '@/services/request'
const route = useRoute()
const router = useRouter()
const form = reactive<ActivityForm>(emptyActivityForm())
const loading = ref(false)
const busy = ref(false)
const error = ref('')
const errors = ref<Record<string, string>>({})
const imageFailed = ref(false)
const saved = ref(JSON.stringify(form))
const completed = ref(false)
const dirty = computed(() => JSON.stringify(form) !== saved.value)
const id = computed(() => (route.params.id ? String(route.params.id) : undefined))
const dates = ['registrationStart', 'registrationEnd', 'startTime', 'endTime'] as const
function inputDate(value: string) {
  if (!value) return ''
  const parts = new Intl.DateTimeFormat('sv-SE', {
    timeZone: 'Asia/Shanghai',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    hour12: false,
  }).format(new Date(value))
  return parts.replace(' ', 'T')
}
function validate() {
  const result: Record<string, string> = {}
  const names = {
    title: '活动名称',
    ...(import.meta.env.VITE_SHOWCASE === 'true' ? {} : { coverUrl: '活动封面' }),
    categoryId: '活动分类',
    campus: '所在校区',
    location: '具体地点',
    organizerName: '举办方',
    registrationStart: '报名开始时间',
    registrationEnd: '报名截止时间',
    startTime: '活动开始时间',
    endTime: '活动结束时间',
    capacity: '人数上限',
  }
  for (const [key, label] of Object.entries(names))
    if (!String(form[key as keyof ActivityForm] ?? '').trim()) result[key] = `请填写${label}`
  if (form.title.length > 200) result.title = '活动名称不能超过 200 字'
  if (!Number.isInteger(form.capacity) || (form.capacity ?? 0) < 1 || (form.capacity ?? 0) > 100000)
    result.capacity = '人数上限须为 1–100000 的整数'
  if (!activityCategories.some((g) => g.children.some((c) => c.id === form.categoryId)))
    result.categoryId = '请选择活动类型'
  if (
    form.coverUrl &&
    !/^https?:\/\//i.test(form.coverUrl) &&
    !form.coverUrl.startsWith('/images/') &&
    !(activityDemoMode && form.coverUrl.startsWith('data:image/'))
  )
    result.coverUrl = '请使用 http/https 图片地址'
  const time = (key: (typeof dates)[number]) => Date.parse(form[key] + '+08:00')
  for (const key of dates)
    if (form[key] && !Number.isFinite(time(key))) result[key] = '时间格式无效'
  if (time('registrationStart') >= time('registrationEnd'))
    result.registrationEnd = '报名截止必须晚于报名开始'
  if (time('registrationEnd') > time('startTime'))
    result.registrationEnd = '报名截止不能晚于活动开始'
  if (time('startTime') >= time('endTime')) result.endTime = '活动结束必须晚于活动开始'
  if (time('registrationEnd') <= Date.now())
    result.registrationEnd = '发布时，报名截止时间必须晚于当前时间'
  if (imageFailed.value) result.coverUrl = '封面无法加载，请更换后再发布'
  if (form.summary.length > 10000) result.summary = '简介不能超过 10000 字'
  errors.value = result
  return !Object.keys(result).length
}
function payload(): ActivityForm {
  const value = { ...form, capacity: typeof form.capacity === 'number' ? form.capacity : null }
  for (const key of dates)
    value[key] = form[key] ? new Date(form[key] + '+08:00').toISOString() : ''
  for (const key of [
    'title',
    'coverUrl',
    'campus',
    'location',
    'organizerName',
    'summary',
    'description',
  ] as const)
    value[key] = value[key].trim()
  value.description = value.summary
  return value
}
async function save(publish: boolean) {
  if (busy.value || loading.value) return
  error.value = ''
  if (publish && !validate()) {
    error.value = '还有信息需要补充，请检查标红的字段。'
    return
  }
  if (
    !publish &&
    form.capacity !== null &&
    String(form.capacity) !== '' &&
    (!Number.isInteger(form.capacity) || form.capacity < 1 || form.capacity > 100000)
  ) {
    error.value = '人数上限须为 1–100000 的整数，也可以暂时留空。'
    return
  }
  // Drafts may omit times, but never serialize malformed date values.
  if (dates.some((key) => form[key] && !Number.isFinite(Date.parse(form[key] + '+08:00')))) {
    error.value = '请清除或修正未填写完整的时间。'
    return
  }
  busy.value = true
  try {
    await saveOwnedActivity(payload(), id.value, publish)
    completed.value = true
    saved.value = JSON.stringify(form)
    await router.push({
      path: '/me/activities',
      query: { tab: publish ? 'published' : 'drafts', saved: publish ? 'published' : 'draft' },
    })
  } catch (e) {
    // Keep entered data if the session expires; logging in in another tab allows retry.
    error.value =
      e instanceof ApiError && e.status === 401
        ? '登录已过期，请在新标签页登录后重试；当前填写内容会保留。'
        : e instanceof Error
          ? e.message
          : '保存失败，请重试。'
  } finally {
    busy.value = false
  }
}
function selectCover(image: string) {
  form.coverUrl = '/images/' + image
  imageFailed.value = false
}
function upload(event: Event) {
  const file = (event.target as HTMLInputElement).files?.[0]
  if (!file) return
  if (!['image/jpeg', 'image/png', 'image/webp'].includes(file.type) || file.size > 1024 * 1024) {
    error.value = '请选择 1MB 以内的 JPG、PNG 或 WebP 图片。'
    return
  }
  const reader = new FileReader()
  reader.onload = () => {
    form.coverUrl = String(reader.result)
    imageFailed.value = false
  }
  reader.onerror = () => {
    error.value = '图片读取失败，请重试。'
  }
  reader.readAsDataURL(file)
}
function beforeUnload(event: BeforeUnloadEvent) {
  if (dirty.value && !completed.value) {
    event.preventDefault()
    event.returnValue = ''
  }
}
onMounted(async () => {
  window.addEventListener('beforeunload', beforeUnload)
  if (!id.value) return
  loading.value = true
  try {
    const value = await getOwnedActivity(id.value)
    if (value.publishStatus !== 'draft') throw new Error('已发布活动不能在草稿编辑器中修改。')
    Object.assign(
      form,
      Object.fromEntries(
        Object.keys(emptyActivityForm()).map((key) => [key, value[key as keyof ActivityForm]]),
      ),
    )
    form.summary = value.summary || value.description || ''
    form.titleFont = value.titleFont || 'sans'
    for (const key of dates) form[key] = inputDate(form[key])
    saved.value = JSON.stringify(form)
  } catch (e) {
    error.value = e instanceof Error ? e.message : '草稿读取失败'
    loadFailed.value = true
  } finally {
    loading.value = false
  }
})
const loadFailed = ref(false)
onUnmounted(() => window.removeEventListener('beforeunload', beforeUnload))
onBeforeRouteLeave(() => {
  if (busy.value && !completed.value) return false
  if (dirty.value && !completed.value) return window.confirm('还有未保存的修改，确定离开吗？')
})
</script>
<template>
  <div class="editor-page">
    <header class="editor-top">
      <RouterLink to="/me/activities" class="back-link"
        ><ArrowLeft :size="17" />My Actiful</RouterLink
      >
      <div class="editor-actions">
        <button class="draft-button" :disabled="busy || loading || loadFailed" @click="save(false)">
          <Save :size="16" />保存草稿</button
        ><button
          class="publish-button"
          :disabled="busy || loading || loadFailed"
          @click="save(true)"
        >
          <LoaderCircle v-if="busy" class="spin" :size="16" />{{ busy ? '正在保存…' : '发布活动'
          }}<ArrowUpRight v-if="!busy" :size="17" />
        </button>
      </div>
    </header>
    <p v-if="activityDemoMode" class="editor-banner">
      演示模式 · 草稿和发布结果仅保存在当前浏览器，支持刷新后继续编辑。
    </p>
    <p v-if="error" role="alert" class="error-banner">
      {{ error
      }}<a v-if="error.includes('登录')" href="/login" target="_blank" rel="noopener">去登录 ↗</a>
    </p>
    <p v-if="loading" class="loading" role="status">正在读取草稿…</p>
    <form v-else-if="!loadFailed" class="editor-grid" novalidate @submit.prevent="save(true)">
      <fieldset class="editor-fields" :disabled="busy">
        <span class="editor-eyebrow"
          >{{ id ? 'KEEP THE IDEA GOING' : 'MAKE SOMETHING HAPPEN' }} / 创建活动</span
        >
        <label for="event-title" class="sr-only">活动名称</label
        ><textarea
          id="event-title"
          v-model="form.title"
          rows="2"
          :style="{ fontFamily: activityTitleFont(form.titleFont) }"
          maxlength="200"
          class="title-input"
          placeholder="未命名活动"
          :aria-invalid="!!errors.title"
        />
        <div class="font-options" role="group" aria-label="活动名称字体">
          <button
            v-for="font in activityFonts"
            :key="font.id"
            type="button"
            :style="{ fontFamily: font.family }"
            :class="{ selected: form.titleFont === font.id }"
            :aria-pressed="form.titleFont === font.id"
            @click="form.titleFont = font.id"
          >
            {{ font.name }}
          </button>
        </div>
        <p v-if="errors.title" class="field-error">{{ errors.title }}</p>
        <div class="category-field">
          <label for="category">活动类型</label
          ><select id="category" v-model="form.categoryId" :aria-invalid="!!errors.categoryId">
            <option :value="null" disabled>选择你的活动类型</option>
            <optgroup v-for="group in activityCategories" :key="group.id" :label="group.name">
              <option v-for="category in group.children" :key="category.id" :value="category.id">
                {{ category.name }}
              </option>
            </optgroup>
          </select>
          <p v-if="errors.categoryId" class="field-error">{{ errors.categoryId }}</p>
        </div>
        <section class="editor-section time-section">
          <DateRangePicker
            label="活动时间"
            :start="form.startTime"
            :end="form.endTime"
            :disabled="busy"
            :error="errors.startTime || errors.endTime"
            @change="
              (start, end) => {
                form.startTime = start
                form.endTime = end
              }
            "
          />
          <DateRangePicker
            label="报名时段"
            :start="form.registrationStart"
            :end="form.registrationEnd"
            :disabled="busy"
            :error="errors.registrationStart || errors.registrationEnd"
            @change="
              (start, end) => {
                form.registrationStart = start
                form.registrationEnd = end
              }
            "
          />
          <p class="field-hint">报名截止前可报名或取消；报名截止不能晚于活动开始。</p>
        </section>
        <section class="editor-section">
          <h2><Building2 :size="19" />举办方</h2>
          <label for="organizer" class="sr-only">举办方名称</label
          ><input
            id="organizer"
            v-model="form.organizerName"
            maxlength="200"
            placeholder="例如：计算机学院、校学生会、摄影社"
            :aria-invalid="!!errors.organizerName"
          />
          <p class="field-hint">请填写学院、学校部门、学生社团等举办单位的完整名称。</p>
          <p v-if="errors.organizerName" class="field-error">{{ errors.organizerName }}</p>
        </section>
        <section class="editor-section">
          <h2><MapPin :size="19" />活动地点</h2>
          <label for="campus"
            >所在校区<input
              id="campus"
              v-model="form.campus"
              maxlength="100"
              placeholder="填写校区名称"
              :aria-invalid="!!errors.campus"
          /></label>
          <p v-if="errors.campus" class="field-error">{{ errors.campus }}</p>
          <label for="location" class="spaced-label"
            >具体地点<input
              id="location"
              v-model="form.location"
              maxlength="500"
              placeholder="例如：大学生活动中心 201 室"
              :aria-invalid="!!errors.location"
          /></label>
          <p v-if="errors.location" class="field-error">{{ errors.location }}</p>
        </section>
        <section class="editor-section">
          <h2><Users :size="19" />人数上限</h2>
          <label for="capacity" class="sr-only">人数上限</label>
          <div class="capacity-input">
            <input
              id="capacity"
              v-model.number="form.capacity"
              type="number"
              min="1"
              max="100000"
              step="1"
              placeholder="人数上限"
              :aria-invalid="!!errors.capacity"
            /><span>人</span>
          </div>
          <p v-if="errors.capacity" class="field-error">{{ errors.capacity }}</p>
        </section>
        <section class="editor-section">
          <h2>活动简介<span>选填</span></h2>
          <label for="summary" class="sr-only">活动简介（选填）</label>
          <textarea
            id="summary"
            v-model="form.summary"
            rows="3"
            maxlength="10000"
            placeholder="用几句话介绍这次活动（选填，最多 10000 字）"
            :aria-invalid="!!errors.summary"
          />
          <p v-if="errors.summary" class="field-error">{{ errors.summary }}</p>
        </section>
        <p class="editor-footnote">
          灵感还没写完？先保存草稿。活动简介选填，其余信息填写完整后即可发布。
        </p>
      </fieldset>
      <aside class="cover-editor">
        <div class="cover-preview">
          <img
            v-if="form.coverUrl && !imageFailed"
            :src="form.coverUrl"
            alt="活动封面预览"
            @error="imageFailed = true"
          />
          <div v-else class="cover-placeholder">
            <span>✱</span>
            <h2>好时光，<br />从这里发生。</h2>
            <p>给你的活动选一张封面</p>
          </div>
        </div>
        <div class="cover-caption"><span>YOUR EVENT, YOUR STORY</span><ImagePlus :size="16" /></div>
        <fieldset :disabled="busy" class="cover-controls">
          <label for="cover-url">活动封面地址</label
          ><input
            id="cover-url"
            v-model="form.coverUrl"
            placeholder="https://…"
            :aria-invalid="!!errors.coverUrl"
            @input="imageFailed = false"
          />
          <p v-if="errors.coverUrl || imageFailed" class="field-error">
            {{ errors.coverUrl || (imageFailed ? '图片无法加载，请更换地址。' : '') }}
          </p>
          <label v-if="activityDemoMode" class="upload-button" for="cover-file"
            ><ImagePlus :size="16" />上传图片<input
              id="cover-file"
              type="file"
              accept="image/jpeg,image/png,image/webp"
              @change="upload"
          /></label>
          <p class="field-hint">
            {{
              activityDemoMode
                ? '支持 JPG / PNG / WebP，1MB 以内。'
                : '请使用可公开访问的图片链接。'
            }}
          </p>
          <div class="preset-covers">
            <button
              v-for="(image, index) in [
                'campus-music-portrait.webp',
                'campus-club-fair-portrait.webp',
                'campus-volunteers-portrait.webp',
              ]"
              :key="image"
              type="button"
              :aria-label="`使用预置封面 ${index + 1}`"
              @click="selectCover(image)"
            >
              <img :src="'/images/' + image" alt="" />
            </button>
          </div>
          <p class="field-hint">也可以选择一张校园预置封面。</p>
        </fieldset>
      </aside>
    </form>
  </div>
</template>
<style scoped>
.editor-page {
  min-height: 100%;
  padding: 0 5.5% 70px;
  color: #f3f0e9;
  background: radial-gradient(ellipse at 95% 10%, #b9a1d911, transparent 50%), #141414;
}
.editor-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 15px;
  min-height: 88px;
  border-bottom: 1px solid #ffffff15;
  position: sticky;
  top: 0;
  z-index: 3;
  background: #141414f5;
}
.back-link {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 12px;
  color: #c9c5bc;
  white-space: nowrap;
}
.editor-actions {
  display: flex;
  gap: 10px;
}
.draft-button,
.publish-button {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12px;
  padding: 12px 17px;
  border: 1px solid #ffffff25;
  border-radius: 8px;
  cursor: pointer;
}
.publish-button {
  background: #c6b2df;
  color: #202516;
  border-color: #c6b2df;
  font-weight: 700;
}
button:disabled {
  opacity: 0.45;
  cursor: wait;
}
.editor-banner {
  margin-top: 20px;
  padding: 12px 16px;
  border: 1px solid #cab4ed30;
  border-radius: 8px;
  color: #c3b2d7;
  font-size: 12px;
}
.error-banner {
  color: #ffb4ad;
  background: #e24f4110;
  border: 1px solid #e24f4150;
  padding: 15px;
  border-radius: 8px;
  margin-top: 20px;
  font-size: 13px;
  line-height: 1.8;
}
.error-banner a {
  margin-left: 12px;
  text-decoration: underline;
}
.editor-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 0.95fr);
  gap: 8%;
  max-width: 1180px;
  margin: 45px auto 0;
}
.editor-eyebrow {
  font-size: 9px;
  letter-spacing: 2px;
  color: #a294b4;
}
.title-input {
  font-size: clamp(32px, 4vw, 55px) !important;
  line-height: 1.25 !important;
  font-weight: 800;
  letter-spacing: -1px;
  border: 0 !important;
  padding: 0 !important;
  margin: 24px 0 18px;
  border-radius: 0 !important;
  resize: none !important;
  background: transparent !important;
}
.title-input::placeholder {
  color: #706c70;
}
input,
textarea,
select {
  display: block;
  width: 100%;
  min-width: 0;
  background: #ffffff04;
  border: 1px solid #ffffff18;
  border-radius: 8px;
  padding: 12px 13px;
  color: #e9e4db;
  font: inherit;
  font-size: 13px;
  line-height: 1.6;
  outline: none;
  color-scheme: dark;
}
input:focus,
textarea:focus,
select:focus {
  border-color: #bca2df;
}
input::placeholder,
textarea::placeholder {
  color: #74716e;
}
textarea {
  resize: vertical;
}
select option,
select optgroup {
  background: #242127;
}
label {
  display: block;
  color: #a09b93;
  font-size: 11px;
  line-height: 1.8;
}
label input,
label select {
  margin-top: 8px;
}
.category-field > label {
  margin-bottom: 8px;
}
.editor-section {
  border-top: 1px solid #ffffff20;
  padding-top: 25px;
  margin-top: 28px;
}
.editor-section h2 {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 18px;
  font-size: 15px;
  font-weight: 600;
}
.editor-section h2 svg {
  color: #c5b2e6;
}
.editor-section h2 span {
  margin-left: auto;
  color: #999088;
  font-size: 10px;
  font-weight: 400;
}
.date-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 20px 12px;
}
.date-grid input {
  padding: 11px 8px;
  font-size: 11px;
}
.field-hint {
  color: #868179;
  font-size: 10px;
  line-height: 1.9;
  margin-top: 10px;
}
.field-error {
  display: block;
  color: #f5a79f;
  font-size: 11px;
  margin-top: 7px;
  line-height: 1.7;
}
[aria-invalid='true'] {
  border-color: #de8c83;
}
.spaced-label {
  margin-top: 18px;
}
.capacity-input {
  display: flex;
  align-items: center;
  gap: 12px;
  color: #a39b90;
  font-size: 13px;
}
.capacity-input input {
  max-width: 160px;
}
.cover-editor {
  position: sticky;
  top: 115px;
  align-self: start;
}
.cover-preview {
  aspect-ratio: 4/5;
  border-radius: 13px;
  overflow: hidden;
  border: 1px solid #ffffff15;
  background: #c7b2df;
}
.cover-preview > img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.cover-placeholder {
  padding: 13%;
  height: 100%;
  display: flex;
  flex-direction: column;
  justify-content: center;
  color: #302839;
  background: radial-gradient(circle at 85% 10%, #e9e1ce, transparent 65%), #c7b2df;
}
.cover-placeholder > span {
  font-size: 100px;
  color: #342d3c;
}
.cover-placeholder h2 {
  font-size: clamp(30px, 3vw, 48px);
  font-weight: 800;
  line-height: 1.35;
  margin-top: 20px;
  letter-spacing: -2px;
}
.cover-placeholder p {
  font-size: 12px;
  margin-top: 28px;
  color: #62526c;
}
.cover-caption {
  display: flex;
  justify-content: space-between;
  align-items: center;
  color: #a99bb8;
  font-size: 9px;
  letter-spacing: 1.5px;
  margin: 16px 0 25px;
}
.cover-controls > label {
  margin-bottom: 8px;
}
.upload-button {
  display: flex !important;
  align-items: center;
  justify-content: center;
  gap: 10px;
  border: 1px dashed #ffffff35;
  padding: 12px;
  border-radius: 8px;
  margin-top: 15px;
  cursor: pointer;
  color: #d3c1e8;
}
.upload-button input {
  position: absolute;
  width: 1px;
  height: 1px;
  opacity: 0;
}
.upload-button:focus-within {
  outline: 2px solid #c6b2df;
}
.preset-covers {
  display: flex;
  gap: 12px;
  margin-top: 20px;
}
.preset-covers button {
  width: 58px;
  height: 70px;
  border: 1px solid #ffffff30;
  border-radius: 5px;
  overflow: hidden;
  cursor: pointer;
}
.preset-covers img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.editor-footnote {
  font-size: 11px;
  color: #8b8379;
  margin-top: 30px;
}
.loading {
  padding: 70px;
  text-align: center;
  color: #ac9bbf;
}
.spin {
  animation: spin 1s linear infinite;
}
@keyframes spin {
  to {
    transform: rotate(360deg);
  }
}
button:focus-visible,
a:focus-visible {
  outline: 2px solid #c6b2df;
  outline-offset: 4px;
}
@media (max-width: 850px) {
  .editor-grid {
    gap: 5%;
  }
  .date-grid {
    grid-template-columns: 1fr;
  }
  .editor-top {
    min-height: 75px;
  }
}
@media (max-width: 640px) {
  .editor-page {
    padding: 0 6% 40px;
  }
  .editor-grid {
    display: flex;
    flex-direction: column;
    gap: 40px;
    margin-top: 32px;
  }
  .cover-editor {
    position: static;
    order: -1;
  }
  .cover-preview {
    aspect-ratio: 1/1;
    max-height: 350px;
  }
  .cover-placeholder > span {
    font-size: 65px;
  }
  .cover-placeholder h2 {
    font-size: 36px;
  }
  .cover-controls {
    margin-bottom: 15px;
  }
  .editor-actions {
    gap: 6px;
  }
  .draft-button,
  .publish-button {
    padding: 10px 9px;
    font-size: 10px;
  }
  .draft-button svg {
    display: none;
  }
  .editor-banner {
    font-size: 10px;
  }
  .date-grid {
    grid-template-columns: 1fr 1fr;
  }
  .title-input {
    font-size: 38px !important;
  }
}
@media (prefers-reduced-motion: reduce) {
  .spin {
    animation: none;
  }
}

/* Follow the application theme for the editor and its controls. */
.editor-page {
  color: var(--foreground);
  background: var(--surface);
}
.editor-top {
  background: var(--surface);
  border-color: var(--border);
}
.back-link {
  color: var(--foreground);
}
.editor-banner {
  color: var(--accent-text);
  border-color: var(--border);
  background: var(--surface-soft);
}
.editor-eyebrow {
  color: var(--muted);
}
.title-input {
  color: var(--foreground);
  font-size: clamp(38px, 4.6vw, 68px) !important;
  margin-bottom: 10px;
  line-height: 1.2 !important;
}
.title-input::placeholder {
  color: var(--muted);
  opacity: 1;
}
.font-options {
  display: flex;
  gap: 8px;
  overflow-x: auto;
  padding: 10px;
  background: var(--surface-soft);
  border-radius: 10px;
  margin: 0 0 24px;
}
.font-options button {
  flex-shrink: 0;
  padding: 10px 16px;
  border: 1px solid transparent;
  border-radius: 30px;
  background: var(--surface-hover);
  color: var(--foreground);
  font-size: 16px;
  cursor: pointer;
}
.font-options button.selected {
  border-color: var(--accent-text);
  background: var(--surface-hover);
  color: var(--foreground);
}
input,
textarea,
select {
  background: var(--surface-soft);
  border-color: var(--border);
  color: var(--foreground);
  color-scheme: inherit;
}
select option,
select optgroup {
  background: var(--surface);
  color: var(--foreground);
}
label {
  color: var(--muted);
}
.editor-section {
  border-color: var(--border);
}
.editor-section h2 {
  color: var(--foreground);
}
.editor-section h2 svg {
  color: var(--accent-text);
}
.field-hint,
.editor-footnote {
  color: var(--muted);
}
.field-error {
  color: var(--danger-text);
}
.cover-caption {
  color: var(--muted);
}
.draft-button {
  color: var(--foreground);
  border-color: var(--border);
  background: var(--surface);
}
.publish-button {
  background: var(--accent);
  color: var(--accent-ink);
  border-color: var(--accent);
}
.upload-button {
  color: var(--accent-text);
  border-color: var(--border);
  background: var(--surface-soft);
}
.preset-covers button {
  border-color: var(--border);
}
.time-section {
  border: 0;
  padding-top: 0;
}
.capacity-input {
  color: var(--muted);
}
@media (max-width: 640px) {
  .title-input {
    font-size: 42px !important;
  }
  .font-options button {
    font-size: 14px;
    padding: 9px 12px;
  }
}
</style>
