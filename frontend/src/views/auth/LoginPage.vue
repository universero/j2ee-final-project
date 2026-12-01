<script setup lang="ts">
import { ref } from 'vue'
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
const email = ref('')
const password = ref('')
</script>

<template>
  <div class="w-full max-w-md rounded-2xl border border-white/10 bg-neutral-900 p-8">
    <h1 class="text-3xl font-bold">Welcome back</h1>

    <p class="mt-2 text-sm text-neutral-400">Log in to continue</p>

    <div v-if="activityDemoMode" class="mt-6 rounded-xl border border-purple-200/30 p-5">
      <p class="text-sm leading-7 text-neutral-300">
        本地演示登录：不验证身份，也不会发送邮箱或密码。
      </p>
      <button
        type="button"
        class="mt-4 w-full rounded-lg bg-purple-200 p-3 font-bold text-neutral-900"
        @click="demoLogin"
      >
        以演示账号继续
      </button>
    </div>
    <p v-if="message" role="status" class="mt-4 text-sm text-amber-200">{{ message }}</p>
    <form
      v-if="!activityDemoMode"
      class="mt-8 space-y-5"
      @submit.prevent="message = '真实登录接口尚未接入，请等待后端联调。'"
    >
      <div>
        <label class="mb-2 block text-sm">Email</label>

        <input
          v-model="email"
          type="email"
          placeholder="Enter your email"
          class="w-full rounded-lg border border-white/10 bg-neutral-800 px-4 py-3 outline-none focus:border-white/50"
        />
      </div>

      <div>
        <label class="mb-2 block text-sm">Password</label>

        <input
          v-model="password"
          type="password"
          placeholder="Enter your password"
          class="w-full rounded-lg border border-white/10 bg-neutral-800 px-4 py-3 outline-none focus:border-white/50"
        />
      </div>

      <button
        type="submit"
        class="w-full rounded-lg bg-white py-3 font-semibold text-black hover:bg-neutral-200"
      >
        Log in
      </button>
    </form>
    <RouterLink to="/explore" class="mt-6 block text-center text-sm text-neutral-400"
      >先浏览活动 →</RouterLink
    >
  </div>
</template>
