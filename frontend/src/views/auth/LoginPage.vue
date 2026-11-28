<script setup lang="ts">
import { ref } from 'vue'

const email = ref('')
const password = ref('')
</script>

<template>
  <div class="w-full max-w-md rounded-2xl border border-white/10 bg-neutral-900 p-8">

    <h1 class="text-3xl font-bold">
      Welcome back
    </h1>

    <p class="mt-2 text-sm text-neutral-400">
      Log in to continue
    </p>

    <form class="mt-8 space-y-5" @submit.prevent>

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

  </div>
</template>