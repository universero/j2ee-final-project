<script setup lang="ts">
</script>

<template>
  <div class="min-h-full bg-neutral-950 p-8">

    <div class="mx-auto max-w-6xl">

      <div class="mb-12 text-center">

        <h1 class="text-6xl font-black">
          explore
        </h1>

        <p class="mt-4 text-neutral-400">
          Find the best events in your city
        </p>

        <div class="mx-auto mt-8 flex max-w-md gap-2 rounded-full border border-white/20 p-2">
          <input
            type="text"
            placeholder="Search for your city"
            class="min-w-0 flex-1 bg-transparent px-4 outline-none"
          />

          <button class="rounded-full bg-white px-5 py-2 text-sm font-semibold text-black">
            Find city
          </button>
        </div>

      </div>

      <div class="grid grid-cols-1 gap-8 md:grid-cols-3">

        <section v-for="city in ['new york city', 'los angeles', 'san francisco']" :key="city">

          <h2 class="mb-5 text-center text-3xl font-bold">
            {{ city }}
          </h2>

          <div
            v-for="i in 2"
            :key="i"
            class="mb-4 h-36 rounded-xl border border-white/10 bg-neutral-800 p-5"
          >
            <div class="font-semibold">
              Sample Event {{ i }}
            </div>

            <p class="mt-3 text-sm text-neutral-400">
              Discover something happening near you.
            </p>
          </div>

        </section>

      </div>

    </div>

  </div>
</template>