<script setup lang="ts">
import { ref } from 'vue'
import {
  accountBackend,
  loginDevelopmentAccount,
  loginStudent,
  loginStudentWithCode,
  registerStudent,
  sendLoginCode,
  sendRegistrationCode,
} from '@/services/account'
import { useRoute, useRouter } from 'vue-router'
import { activityDemoMode } from '@/services/myActivities'
import { safeReturnPath, startDemoSession } from '@/services/session'

const route = useRoute()
const router = useRouter()
const message = ref('')
async function demoLogin() {
  startDemoSession()
  await router.replace(safeReturnPath(route.query.redirect))
}
const developmentLogin = import.meta.env.DEV && accountBackend
const localDemoLogin = import.meta.env.DEV && activityDemoMode
const showcase = import.meta.env.VITE_SHOWCASE === 'true'
const selectedAccount = ref(1)
async function backendLogin() {
  message.value = ''
  busy.value = true
  try {
    await loginDevelopmentAccount(selectedAccount.value)
    await router.replace(safeReturnPath(route.query.redirect))
  } catch (e) {
    message.value = e instanceof Error ? e.message : '登录失败'
  } finally {
    busy.value = false
  }
}
const registering = ref(false)
const method = ref<'password' | 'email'>('password')
const busy = ref(false)
const name = ref('')
const studentNo = ref('')
const email = ref('')
const password = ref('')
const code = ref('')
const emailInput = ref<HTMLInputElement>()
const studentNoInput = ref<HTMLInputElement>()

function clearCredentials() {
  password.value = ''
  code.value = ''
  message.value = ''
}

function switchMode() {
  registering.value = !registering.value
  clearCredentials()
}

async function requestCode() {
  if (!studentNoInput.value?.reportValidity()) return
  if (registering.value && !emailInput.value?.reportValidity()) return
  message.value = ''
  busy.value = true
  try {
    if (registering.value) {
      await sendRegistrationCode(studentNo.value, email.value)
      message.value = '验证码已发送，5 分钟内有效。'
    } else {
      await sendLoginCode(studentNo.value)
      message.value = '如果该学号已绑定学校邮箱，请查收登录验证码。验证码 5 分钟内有效。'
    }
  } catch (e) {
    message.value = e instanceof Error ? e.message : '验证码发送失败'
  } finally {
    busy.value = false
  }
}

async function submit() {
  message.value = ''
  busy.value = true
  try {
    if (registering.value) {
      await registerStudent({
        name: name.value,
        studentNo: studentNo.value,
        email: email.value,
        password: password.value,
        code: code.value,
      })
    } else if (method.value === 'password') {
      await loginStudent(studentNo.value, password.value)
    } else {
      await loginStudentWithCode(studentNo.value, code.value)
    }
    await router.replace(safeReturnPath(route.query.redirect))
  } catch (e) {
    message.value = e instanceof Error ? e.message : '登录或注册失败'
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <div class="w-full max-w-md rounded-2xl border border-white/10 bg-neutral-900 p-8">
    <h1 class="text-3xl font-bold">{{ registering ? '注册学生账号' : 'Welcome back' }}</h1>

    <p v-if="message" role="status" class="mt-4 text-sm text-amber-200">{{ message }}</p>
    <form v-if="accountBackend" class="mt-6" @submit.prevent="submit">
      <fieldset :disabled="busy" class="min-w-0 space-y-4">
        <label class="block text-sm">
          学号
          <input
            ref="studentNoInput"
            v-model.trim="studentNo"
            autocomplete="username"
            pattern="[A-Za-z0-9\-]{1,50}"
            maxlength="50"
            required
            class="auth-input"
          />
        </label>
        <fieldset v-if="!registering" class="space-y-2">
          <legend class="text-sm">登录方式</legend>
          <div class="flex flex-wrap gap-x-5 gap-y-2">
            <label class="flex items-center gap-2 text-sm">
              <input
                v-model="method"
                type="radio"
                name="login-method"
                value="password"
                class="accent-purple-200"
                @change="clearCredentials"
              />
              密码登录
            </label>
            <label class="flex items-center gap-2 text-sm">
              <input
                v-model="method"
                type="radio"
                name="login-method"
                value="email"
                class="accent-purple-200"
                @change="clearCredentials"
              />
              邮箱验证码登录
            </label>
          </div>
        </fieldset>
        <template v-if="registering">
          <label class="block text-sm">
            姓名
            <input
              v-model.trim="name"
              autocomplete="name"
              maxlength="50"
              required
              class="auth-input"
            />
          </label>
          <label class="block text-sm">
            学校邮箱
            <input
              ref="emailInput"
              v-model.trim="email"
              type="email"
              maxlength="191"
              required
              autocomplete="email"
              class="auth-input"
            />
          </label>
        </template>
        <label v-if="registering || method === 'password'" class="block text-sm">
          密码
          <input
            v-model="password"
            type="password"
            :autocomplete="registering ? 'new-password' : 'current-password'"
            :minlength="registering ? 8 : undefined"
            maxlength="128"
            required
            class="auth-input"
          />
        </label>
        <div v-if="registering || method === 'email'" class="flex items-end gap-2">
          <label class="min-w-0 flex-1 text-sm">
            邮箱验证码
            <input
              v-model.trim="code"
              inputmode="numeric"
              autocomplete="one-time-code"
              pattern="[0-9]{6}"
              maxlength="6"
              required
              class="auth-input"
            />
          </label>
          <button
            type="button"
            class="whitespace-nowrap rounded-md bg-neutral-800 px-3 py-3 text-sm"
            @click="requestCode"
          >
            发送验证码
          </button>
        </div>
        <button
          type="submit"
          class="w-full rounded-lg bg-white py-3 font-semibold text-black hover:bg-neutral-200"
        >
          {{
            registering ? '创建学生账号' : method === 'password' ? '使用密码登录' : '使用验证码登录'
          }}
        </button>
        <button type="button" class="block text-sm text-purple-200" @click="switchMode">
          {{ registering ? '已有账号，返回登录' : '注册学生账号' }}
        </button>
      </fieldset>
    </form>
    <details v-if="developmentLogin" class="mt-6 border-t border-white/10 pt-4">
      <summary class="cursor-pointer text-sm text-neutral-400">开发演示账号</summary>
      <div class="mt-3 space-y-3">
        <select
          v-model="selectedAccount"
          aria-label="选择演示账号"
          class="w-full rounded-lg bg-neutral-800 p-3"
        >
          <option :value="1">张同学 · 学生演示账号</option>
          <option :value="2">李老师 · 教师演示账号</option>
          <template v-if="showcase">
            <option :value="-1">陈同学 · 学生体验账号</option>
            <option :value="-503">院级活动管理员</option>
            <option :value="-515">社团活动管理员</option>
          </template>
        </select>
        <button
          class="w-full rounded-lg bg-purple-200 p-3 font-bold text-neutral-900"
          :disabled="busy"
          @click="backendLogin"
        >
          登录
        </button>
      </div>
    </details>
    <button
      v-else-if="localDemoLogin"
      type="button"
      class="mt-4 w-full rounded-lg bg-purple-200 p-3 font-bold text-neutral-900"
      @click="demoLogin"
    >
      以演示账号继续
    </button>
    <RouterLink to="/explore" class="mt-6 block text-center text-sm text-neutral-400"
      >先浏览活动 →</RouterLink
    >
  </div>
</template>

<style scoped>
.auth-input {
  display: block;
  width: 100%;
  margin-top: 0.375rem;
  padding: 0.65rem 0.75rem;
  border: 1px solid #ffffff26;
  border-radius: 0.5rem;
  background: #262626;
}
</style>
