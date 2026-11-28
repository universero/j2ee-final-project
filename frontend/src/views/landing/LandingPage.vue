<script setup lang="ts">
import { RouterLink } from 'vue-router'
</script>

<template>
  <div class="min-h-screen bg-black text-white">

    <header class="mx-auto flex max-w-5xl items-center justify-between px-6 py-8">

      <div class="text-3xl font-bold">
        Actiful
      </div>

      <nav class="flex items-center gap-8 text-sm">
        <RouterLink to="/explore" class="hover:text-neutral-400">
          Explore
        </RouterLink>

        <RouterLink to="/login" class="hover:text-neutral-400">
          Log in
        </RouterLink>
      </nav>

    </header>

    <main class="mx-auto flex min-h-[70vh] max-w-5xl items-center px-6">

      <div>
        <h1 class="text-7xl font-black leading-none tracking-tight">
          PARTIES
          <br />
          ARE BACK
        </h1>

        <p class="mt-6 text-xl text-neutral-300">
          Create invites & discover events
        </p>

        <div class="mt-8 flex gap-4">

          <RouterLink
            to="/explore"
            class="rounded-md bg-white px-6 py-3 font-semibold text-black transition-colors hover:bg-neutral-200"
          >
            Explore events
          </RouterLink>

          <RouterLink
            to="/login"
            class="rounded-md border border-white/30 px-6 py-3 transition-colors hover:bg-white/10"
          >
            Log in
          </RouterLink>

        </div>
      </div>

    </main>

  </div>
</template>