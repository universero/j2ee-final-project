<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  UserRound,
  Camera,
  IdCard,
  Landmark,
  Mail,
  PencilLine,
  Settings,
  LogOut,
  ArrowRightLeft,
  Trash2,
  ArrowUpRight,
  X,
} from 'lucide-vue-next'
import { activityDemoMode, getMyActivities, type ActivityListItem } from '@/services/myActivities'
import {
  getProfile,
  saveDemoProfile,
  updateProfile,
  uploadAvatar,
  resetAvatar,
  roleLabels,
  type Profile,
  type ProfileEdit,
} from '@/services/profile'
import { accountBackend, accountRequest, logoutAccount, closeAccount } from '@/services/account'
import { ApiError } from '@/services/request'
import { hasDemoSession, endDemoSession } from '@/services/session'
import ActivityCalendar, { type CalendarActivity } from '@/components/event/ActivityCalendar.vue'
const router = useRouter()
const profile = ref<Profile | null>(null)
const created = ref<ActivityListItem[]>([])
const joined = ref<ActivityListItem[]>([])
const loading = ref(true)
const error = ref('')
const notice = ref('')
const settingsOpen = ref(false)
const editing = ref(false)
const form = ref<ProfileEdit>({
  nickname: '',
  name: '',
  studentNo: '',
  userType: 'STUDENT',
  department: '',
})
const saving = ref(false)
const closing = ref(false)
const confirmation = ref('')
const avatarFailed = ref(false)
const input = ref<HTMLInputElement | null>(null)
const calendarItems = computed<CalendarActivity[]>(() => {
  const entries = new Map<string, CalendarActivity>()
  for (const [items, label] of [
    [created.value, '我创建的'],
    [joined.value, '我参加的'],
  ] as const) {
    for (const item of items) {
      // Drafts have no public detail; manage them in My Actiful.
      if (item.publishStatus !== 'published' || !Number.isFinite(Date.parse(item.startTime)))
        continue
      const existing = entries.get(item.id)
      entries.set(item.id, {
        id: item.id,
        title: item.title,
        coverImageUrl: item.coverUrl,
        startTime: item.startTime,
        category: 'OTHER',
        campus: '',
        location: '',
        participantCount: 0,
        relationship: existing ? '我创建并参加的' : label,
      })
    }
  }
  return [...entries.values()]
})
async function load() {
  loading.value = true
  error.value = ''
  try {
    profile.value = await getProfile()
    form.value = { ...profile.value }
    if (accountBackend || !activityDemoMode || hasDemoSession()) {
      const result = accountBackend
        ? await accountRequest<{ created: ActivityListItem[]; joined: ActivityListItem[] }>(
            '/me/activities',
          )
        : await getMyActivities()
      created.value = result.created
      joined.value = result.joined
    }
  } catch (e) {
    if (e instanceof ApiError && e.status === 401) {
      await router.replace('/login?redirect=/home')
      return
    }
    error.value = e instanceof Error ? e.message : '个人中心加载失败。'
  } finally {
    loading.value = false
  }
}
onMounted(load)
async function persistAvatar(value: string) {
  if (!profile.value) return
  try {
    const next = { ...profile.value, avatarUrl: value }
    if (accountBackend) {
      await resetAvatar()
    } else saveDemoProfile(next)
    profile.value = next
    notice.value = accountBackend ? '已恢复默认头像。' : '头像已保存到此浏览器。'
  } catch {
    notice.value = '保存失败，请检查浏览器存储空间。'
  }
}
async function upload(event: Event) {
  const target = event.target as HTMLInputElement
  const file = target.files?.[0]
  target.value = ''
  if (!file) return
  if (
    !['image/jpeg', 'image/png', 'image/webp'].includes(file.type) ||
    file.size > 2 * 1024 * 1024
  ) {
    notice.value = '请选择不超过 2 MB 的 JPG、PNG 或 WebP 图片。'
    return
  }
  if (accountBackend) {
    try {
      const avatarUrl = await uploadAvatar(file)
      if (profile.value) profile.value = { ...profile.value, avatarUrl }
      avatarFailed.value = false
      notice.value = '头像已上传。'
    } catch (e) {
      notice.value = e instanceof Error ? e.message : '头像上传失败'
    }
    return
  }
  const reader = new FileReader()
  reader.onload = () => {
    const image = new Image()
    image.onload = () => persistAvatar(String(reader.result))
    image.onerror = () => {
      notice.value = '无法读取这张图片，请重新选择。'
    }
    image.src = String(reader.result)
  }
  reader.onerror = () => {
    notice.value = '图片读取失败，请重试。'
  }
  reader.readAsDataURL(file)
}
function startEditing() {
  if (!profile.value) return
  const { nickname, name, studentNo, userType, department } = profile.value
  form.value = { nickname, name, studentNo, userType, department }
  editing.value = true
}
async function saveDetails() {
  if (saving.value) return
  saving.value = true
  try {
    profile.value = await updateProfile(form.value)
    editing.value = false
    notice.value = '个人资料已保存。'
  } catch (e) {
    notice.value = e instanceof Error ? e.message : '保存失败，请重试。'
  } finally {
    saving.value = false
  }
}
async function leave(switchAccount = false) {
  try {
    if (accountBackend) await logoutAccount()
    endDemoSession()
    await router.replace(switchAccount ? '/login?redirect=/home' : '/')
  } catch (e) {
    notice.value = e instanceof Error ? e.message : '退出失败，请重试。'
  }
}
function cancelClosure() {
  closing.value = false
  confirmation.value = ''
}
function openClosure() {
  closing.value = true
  settingsOpen.value = false
}
async function removeAccount() {
  if (confirmation.value !== '注销账号' || saving.value) return
  saving.value = true
  try {
    if (accountBackend) await closeAccount()
    else {
      window.localStorage.removeItem('actiful.profile.demo.v1')
      window.localStorage.removeItem('actiful.activities.demo.v1')
    }
    endDemoSession()
    await router.replace('/login')
  } catch (e) {
    notice.value = e instanceof Error ? e.message : '注销失败，请重试。'
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <div class="home-page">
    <header class="home-heading">
      <div>
        <span class="eyebrow">YOUR LITTLE CORNER</span>
        <h1>我的主页<span>✱</span></h1>
      </div>
      <RouterLink to="/explore">发现新活动 <ArrowUpRight :size="18" /></RouterLink>
    </header>
    <p v-if="loading" role="status">正在加载个人中心…</p>
    <div v-else-if="error" role="alert">{{ error }} <button @click="load">重试</button></div>
    <div v-else-if="profile" class="home-grid">
      <section class="profile-panel" aria-label="个人资料">
        <div
          class="profile-cover campus-gradient prism-top prism-top--loop"
          aria-hidden="true"
        ></div>
        <div class="avatar-wrap">
          <div class="avatar">
            <img
              v-if="profile.avatarUrl && !avatarFailed"
              :src="profile.avatarUrl"
              alt="我的头像"
              @error="avatarFailed = true"
            /><UserRound v-else :size="58" :stroke-width="1.4" />
          </div>
          <button class="camera" aria-label="上传头像" @click="input?.click()">
            <Camera :size="16" />
          </button>
        </div>
        <input
          ref="input"
          type="file"
          accept="image/jpeg,image/png,image/webp"
          class="file-input"
          aria-label="选择头像文件"
          @change="upload"
        />
        <button v-if="profile.avatarUrl" class="text-button" @click="persistAvatar('')">
          使用默认头像
        </button>
        <form v-if="editing" class="profile-form" @submit.prevent="saveDetails">
          <label>昵称<input v-model.trim="form.nickname" maxlength="50" required /></label>
          <label>姓名<input v-model.trim="form.name" maxlength="50" required /></label>
          <label
            >用户类型<select v-model="form.userType" :disabled="profile.studentLogin">
              <option value="STUDENT">学生</option>
              <option value="TEACHER">老师</option>
            </select></label
          >
          <label
            >{{ form.userType === 'STUDENT' ? '学号' : '工号（选填）'
            }}<input
              v-model.trim="form.studentNo"
              maxlength="50"
              pattern="[A-Za-z0-9-]{0,50}"
              :required="form.userType === 'STUDENT'"
              :readonly="profile.studentLogin"
          /></label>
          <label
            >学院 / 院系<input v-model.trim="form.department" maxlength="100" required
          /></label>
          <div>
            <button type="submit" :disabled="saving">{{ saving ? '保存中…' : '保存资料' }}</button
            ><button type="button" :disabled="saving" @click="editing = false">取消</button>
          </div>
        </form>
        <template v-else>
          <button class="nickname" title="点击编辑资料" @click="startEditing">
            {{ profile.nickname }}
          </button>
          <div class="roles">
            <span class="user-type">{{ profile.userType === 'TEACHER' ? '老师' : '学生' }}</span>
            <span v-for="role in profile.roles" :key="role">{{ roleLabels[role] }}</span>
            <span v-if="!profile.roles.length">普通用户</span>
          </div>
          <dl class="profile-info">
            <div>
              <dt>
                <IdCard :size="16" aria-hidden="true" />{{
                  profile.userType === 'STUDENT' ? '学生信息' : '教师信息'
                }}
              </dt>
              <dd>
                {{ profile.name || '姓名待完善' }} ·
                {{ profile.userType === 'STUDENT' ? '学号' : '工号' }}
                {{ profile.studentNo || '待完善' }}
              </dd>
            </div>
            <div>
              <dt><Landmark :size="16" aria-hidden="true" />学院 / 院系</dt>
              <dd>{{ profile.department || '院系待完善' }}</dd>
            </div>
            <div>
              <dt><Mail :size="16" aria-hidden="true" />登录邮箱</dt>
              <dd>{{ profile.email }}</dd>
            </div>
          </dl>
          <button class="edit-profile" @click="startEditing">
            <PencilLine :size="15" aria-hidden="true" />编辑个人资料
          </button>
        </template>
      </section>
      <div class="activity-sections">
        <ActivityCalendar :personal-items="calendarItems" current-month-only />
        <RouterLink to="/me/activities" class="text-button"
          >在 My Actiful 管理活动与草稿 <ArrowUpRight :size="16"
        /></RouterLink>
      </div>
    </div>
    <p v-if="notice" class="notice" role="status">{{ notice }}</p>
    <div v-if="closing" class="closure-backdrop" @keydown.esc="closing = false">
      <section
        role="dialog"
        aria-modal="true"
        aria-labelledby="closure-title"
        class="closure-dialog"
      >
        <h2 id="closure-title">注销账号</h2>
        <p>
          注销后账号无法恢复，个人资料将被清除，所有登录会话失效。活动历史会保留。请输入“注销账号”确认。
        </p>
        <form @submit.prevent="removeAccount">
          <input v-model="confirmation" aria-label="注销确认文字" autocomplete="off" />
          <div>
            <button type="button" :disabled="saving" @click="cancelClosure">取消</button
            ><button type="submit" :disabled="confirmation !== '注销账号' || saving">
              {{ saving ? '处理中…' : '确认注销' }}
            </button>
          </div>
        </form>
      </section>
    </div>
    <div class="account-settings" @keydown.esc="settingsOpen = false">
      <section
        v-if="settingsOpen"
        id="account-options"
        class="settings-panel"
        aria-label="账号设置"
      >
        <header>
          <strong>账号设置</strong
          ><button aria-label="关闭设置" @click="settingsOpen = false"><X :size="18" /></button>
        </header>
        <button @click="leave()"><LogOut :size="18" />退出登录</button
        ><button @click="leave(true)"><ArrowRightLeft :size="18" />切换账号</button
        ><button class="danger" @click="openClosure"><Trash2 :size="18" />注销账号</button>
      </section>
      <button
        class="settings-toggle"
        aria-controls="account-options"
        :aria-expanded="settingsOpen"
        aria-label="账号设置"
        @click="settingsOpen = !settingsOpen"
      >
        <Settings :size="22" />
      </button>
    </div>
  </div>
</template>

<style scoped>
.profile-form {
  display: grid;
  gap: 12px;
  text-align: left;
  margin: 20px 0;
}
.profile-form label {
  display: grid;
  gap: 7px;
  font-size: 12px;
  color: var(--muted);
}
.profile-form input,
.profile-form select,
.closure-dialog input {
  width: 100%;
  padding: 10px;
  background: var(--background);
  color: var(--foreground);
  border: 1px solid #8885;
  border-radius: 8px;
}
.profile-form button,
.closure-dialog button {
  background: #c6b2df;
  color: #242028;
  border-radius: 8px;
  padding: 9px 14px;
  font-size: 12px;
  margin: 6px 6px 0 0;
}
button:disabled {
  opacity: 0.5;
  cursor: default;
}
.closure-backdrop {
  position: fixed;
  inset: 0;
  background: #0009;
  display: grid;
  place-items: center;
  z-index: 120;
  padding: 24px;
}
.closure-dialog {
  background: var(--surface);
  padding: 28px;
  border: 1px solid #8885;
  border-radius: 20px;
  max-width: 420px;
}
.closure-dialog p {
  font-size: 13px;
  line-height: 1.8;
  margin: 18px 0;
}

.home-page {
  min-height: 100%;
  padding: 48px 5vw 110px calc(var(--app-sidebar-width) + 5vw);
  background: var(--background);
  color: var(--foreground);
}
.home-heading,
.activity-section > header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
}
.eyebrow {
  font-size: 10px;
  letter-spacing: 2px;
  color: var(--muted);
}
h1 {
  font-size: clamp(30px, 4vw, 50px);
  font-weight: 800;
  letter-spacing: -2px;
  margin: 8px 0;
}
h1 span {
  color: #c6b2df;
  margin-left: 14px;
}
a {
  text-decoration: none;
  color: inherit;
}
.home-heading a,
.activity-section header > a {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  color: var(--accent-text);
  white-space: nowrap;
}
.home-grid {
  display: grid;
  grid-template-columns: minmax(240px, 0.8fr) minmax(0, 2fr);
  gap: 5vw;
  max-width: 1450px;
  margin: 0 auto;
}
.profile-panel {
  --tint: color-mix(in srgb, var(--accent-text) 10%, var(--surface));
  position: relative;
  isolation: isolate;
  display: flex;
  flex-direction: column;
  min-height: 586px;
  min-width: 0;
  text-align: center;
  padding: 32px clamp(16px, 2vw, 28px) 24px;
  border: 1px solid var(--border);
  border-radius: 24px;
  background: var(--surface);
  box-shadow: 0 12px 36px rgb(30 22 55 / 6%);
  align-self: start;
  overflow-wrap: anywhere;
}
.profile-cover {
  position: absolute;
  z-index: -1;
  inset: 0 0 auto;
  height: 94px;
  border-radius: 23px 23px 0 0;
  overflow: hidden;
}
.avatar-wrap {
  position: relative;
  width: 120px;
  margin: 0 auto 14px;
}
.avatar {
  width: 100%;
  aspect-ratio: 1;
  grid-template: minmax(0, 1fr) / minmax(0, 1fr);
  border-radius: 50%;
  background: var(--tint);
  border: 4px solid var(--surface);
  box-shadow: 0 3px 12px rgb(40 25 68 / 10%);
  display: grid;
  place-items: center;
  color: var(--accent-text);
  overflow: hidden;
}
.avatar img {
  width: 100%;
  height: 100%;
  min-height: 0;
  object-fit: cover;
}
.camera {
  position: absolute;
  bottom: 1px;
  right: 1px;
  border-radius: 50%;
  padding: 8px;
  background: var(--accent);
  color: var(--accent-ink);
  border: 3px solid var(--surface);
}
button {
  cursor: pointer;
}
.file-input {
  display: none;
}
.nickname {
  display: block;
  max-width: 100%;
  margin: 0 auto;
  font-size: 24px;
  font-weight: 750;
  line-height: 1.35;
}
.nickname:hover {
  color: var(--accent-text);
}
.roles {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 6px;
  margin: 10px 0 20px;
}
.roles span {
  font-size: 12px;
  background: var(--tint);
  color: var(--accent-text);
  border-radius: 99px;
  padding: 4px 11px;
}
.roles .user-type {
  background: var(--surface-soft);
  color: var(--foreground);
}
.profile-info {
  text-align: left;
  border-top: 1px solid var(--border);
  flex: 1;
  align-content: space-evenly;
  padding: 18px 0 22px;
  display: grid;
  gap: 15px;
}
.profile-info dt {
  display: flex;
  align-items: center;
  gap: 9px;
  color: var(--muted);
  font-size: 12px;
}
.profile-info svg {
  color: var(--accent-text);
  flex: none;
}
.profile-info dd {
  margin: 3px 0 0 25px;
  font-size: 14px;
  font-weight: 500;
}
.edit-profile {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  width: 100%;
  padding: 10px;
  border-radius: 12px;
  background: var(--tint);
  color: var(--accent-text);
  font-size: 14px;
  font-weight: 600;
}
.edit-profile:hover,
.camera:hover {
  background: var(--accent-text);
  color: var(--surface);
}
.profile-form button[type='button'] {
  background: var(--surface-soft);
  color: var(--foreground);
}
.profile-panel :focus-visible {
  outline: 2px solid var(--accent-text);
  outline-offset: 2px;
}
.text-button {
  font-size: 13px;
  color: var(--accent-text);
  margin-bottom: 12px;
}
.text-button:hover {
  text-decoration: underline;
}
.nickname-form {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  justify-content: center;
  margin: 15px 0;
}
.nickname-form input {
  width: 100%;
  padding: 8px;
  background: var(--background);
  border: 1px solid #8886;
  border-radius: 6px;
  color: inherit;
}
.nickname-form button {
  background: #c6b2df;
  color: #242028;
  padding: 5px 10px;
  border-radius: 5px;
}
.activity-sections {
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.activity-sections > a {
  display: inline-flex;
  align-items: center;
  align-self: start;
  gap: 5px;
}
.activity-section {
  border: 1px solid #8883;
  border-radius: 24px;
  padding: 26px;
  background: var(--surface);
}
h2 {
  font-size: 22px;
  font-weight: 700;
  margin: 8px 0 24px;
}
h2 span {
  font-size: 12px;
  font-weight: 400;
  margin-left: 8px;
  color: var(--muted);
}
.cards {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
}
.card-cover {
  position: relative;
  aspect-ratio: 1.3;
  border-radius: 12px;
  background: #c6b2df15;
  overflow: hidden;
  display: grid;
  place-items: center;
  color: #c6b2df;
}
.card-cover img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.card-cover span {
  position: absolute;
  top: 9px;
  left: 9px;
  padding: 4px 8px;
  border-radius: 99px;
  background: #171717bb;
  color: white;
  font-size: 10px;
}
.activity-card h3 {
  font-size: 14px;
  font-weight: 600;
  margin: 12px 0 7px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.activity-card p {
  display: flex;
  justify-content: space-between;
  color: var(--muted);
  font-size: 11px;
}
.empty-state {
  min-height: 155px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-direction: column;
  gap: 20px;
  border: 1px dashed #8883;
  border-radius: 14px;
  color: var(--muted);
  font-size: 13px;
}
.empty-state a {
  display: flex;
  align-items: center;
  gap: 8px;
  color: #ad91c7;
}
.account-settings {
  position: fixed;
  right: 22px;
  bottom: 78px;
  z-index: 50;
}
.settings-toggle {
  display: grid;
  place-items: center;
  width: 44px;
  height: 44px;
  background: var(--surface);
  color: var(--foreground);
  border: 1px solid #8885;
  border-radius: 50%;
}
.settings-panel {
  width: 220px;
  margin-bottom: 12px;
  padding: 12px;
  border: 1px solid #8884;
  border-radius: 16px;
  background: var(--surface);
  box-shadow: 0 12px 40px #0004;
}
.settings-panel header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 8px;
  font-size: 13px;
}
.settings-panel button {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  padding: 12px;
  border: 0;
  border-radius: 8px;
  background: transparent;
  color: inherit;
  text-align: left;
  font-size: 12px;
}
.settings-panel header button {
  width: auto;
  padding: 0;
}
.settings-panel button:hover {
  background: #c6b2df18;
}
.settings-panel .danger {
  color: #d88693;
}
.notice {
  margin-top: 24px;
  font-size: 13px;
  color: var(--accent-text);
}
button:focus-visible,
a:focus-visible {
  outline: 2px solid #c6b2df;
  outline-offset: 4px;
}
@media (max-width: 1050px) {
  .home-grid {
    grid-template-columns: 240px minmax(0, 1fr);
    gap: 24px;
  }
  .cards {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
  .cards .activity-card:nth-child(3) {
    display: none;
  }
  .activity-section {
    padding: 20px;
  }
}
@media (max-width: 760px) {
  .home-page {
    padding: 28px 20px 100px calc(var(--app-sidebar-width) + 20px);
  }
  .home-grid {
    grid-template-columns: 1fr;
  }
  .home-heading {
    align-items: start;
  }
  .home-heading > a {
    margin-top: 20px;
  }
  .profile-panel {
    padding: 26px 16px;
  }
  .activity-section > header {
    gap: 8px;
  }
  h2 {
    font-size: 18px;
  }
  .cards {
    gap: 12px;
  }
}
</style>
